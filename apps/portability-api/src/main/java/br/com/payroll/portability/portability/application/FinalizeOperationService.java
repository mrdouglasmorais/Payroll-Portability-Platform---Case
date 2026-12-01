package br.com.payroll.portability.portability.application;

import br.com.payroll.portability.portability.domain.BusinessStatus;
import br.com.payroll.portability.portability.domain.PortabilityOperation;
import br.com.payroll.portability.portability.domain.ReceivingAccount;
import br.com.payroll.portability.schedule.application.InstallmentRepository;
import br.com.payroll.portability.schedule.domain.InstallmentSnapshot;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import br.com.payroll.portability.shared.observability.PortabilityTelemetry;
import br.com.payroll.portability.shared.observability.SensitiveData;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FinalizeOperationService {

    private static final Logger log = LoggerFactory.getLogger(FinalizeOperationService.class);

    private final PortabilityOperationRepository operationRepository;
    private final InstallmentRepository installmentRepository;
    private final ProcessingJobRepository jobRepository;
    private final PortabilityProperties portabilityProperties;
    private final Clock clock;
    private final PortabilityTelemetry telemetry;

    public FinalizeOperationService(
            PortabilityOperationRepository operationRepository,
            InstallmentRepository installmentRepository,
            ProcessingJobRepository jobRepository,
            PortabilityProperties portabilityProperties,
            Clock clock,
            PortabilityTelemetry telemetry) {
        this.operationRepository = operationRepository;
        this.installmentRepository = installmentRepository;
        this.jobRepository = jobRepository;
        this.portabilityProperties = portabilityProperties;
        this.clock = clock;
        this.telemetry = telemetry;
    }

    @Transactional
    public boolean attachProtocolWithFence(
            UUID operationId, String protocol, UUID jobId, long fenceToken, String workerId) {
        lockFenceOrThrow(jobId, fenceToken, workerId);
        PortabilityOperation operation = operationRepository.findById(operationId).orElseThrow();
        if (operation.centralProtocol() != null) {
            return true;
        }
        Instant now = clock.instant();
        operation.attachProtocol(protocol, now);
        operationRepository.saveOutcome(operation);
        if (!jobRepository.stillOwns(jobId, fenceToken, workerId)) {
            throw new StaleFenceException("Fence lost after protocol attach");
        }
        return true;
    }

    @Transactional
    public boolean confirmWithFence(
            UUID operationId, UUID jobId, long fenceToken, String workerId) {
        lockFenceOrThrow(jobId, fenceToken, workerId);
        PortabilityOperation operation = operationRepository.findById(operationId).orElseThrow();
        if (operation.businessStatus().isTerminal()) {
            return jobRepository.markSucceededIfOwned(jobId, fenceToken, workerId, clock.instant())
                    == 1;
        }
        Instant now = clock.instant();
        // Central CONFIRMADA is source of truth: never reject locally after Central accepted.
        // Cutoff is enforced before SUBMIT; if it slipped past during poll, alert only.
        String cutoffAlert = cutoffViolation(operation);
        operation.confirm(now);
        for (String externalId : operation.externalInstallmentIds()) {
            InstallmentSnapshot installment =
                    installmentRepository.findByExternalId(externalId).orElseThrow();
            installment.markPorted(operation.receivingAccount());
            installmentRepository.save(installment);
            operationRepository.consumeReservation(operationId, externalId, now);
        }
        // SQS_10_IDEMPOTENT_CONFIRM — UPDATE condicional = at-least-once (SQS pode repetir).
        // Mesmo papel da Idempotency-Key na Central.
        int updated = operationRepository.saveOutcomeIfPending(operation, BusinessStatus.PENDENTE);
        if (updated == 0) {
            throw new StaleFenceException("Operation left PENDENTE concurrently");
        }
        if (jobRepository.markSucceededIfOwned(jobId, fenceToken, workerId, now) != 1) {
            throw new StaleFenceException("Fence lost after financial confirm");
        }
        telemetry.operationConfirmed();
        ReceivingAccount dest = operation.receivingAccount();
        // operationId/correlationId already in MDC during worker; do not duplicate key-values
        // (ECS).
        log.atInfo()
                .addKeyValue(LogFields.EVENT, LogEvents.PORTABILITY_CONFIRMED)
                .addKeyValue(LogFields.RECEIVING_BANK, dest.bank())
                .addKeyValue(
                        LogFields.RECEIVING_AGENCY_MASKED, SensitiveData.maskAgency(dest.agency()))
                .addKeyValue(
                        LogFields.RECEIVING_ACCOUNT_MASKED,
                        SensitiveData.maskAccount(dest.account()))
                .log("Portability confirmed");
        if (cutoffAlert != null) {
            log.atWarn()
                    .addKeyValue(LogFields.EVENT, LogEvents.PORTABILITY_CONFIRMED_AFTER_CUTOFF)
                    .addKeyValue(LogFields.REJECTION_REASON, cutoffAlert)
                    .log(
                            "Central already confirmed; local cutoff would have failed —"
                                    + " confirming and alerting only");
        }
        return true;
    }

    /**
     * Pre-SUBMIT gate: if discount cutoff already passed, reject locally without calling Central.
     *
     * @return violation reason, or {@code null} if still eligible
     */
    public String cutoffViolationReason(PortabilityOperation operation) {
        return cutoffViolation(operation);
    }

    @Transactional
    public boolean rejectWithFence(
            UUID operationId, String reason, UUID jobId, long fenceToken, String workerId) {
        lockFenceOrThrow(jobId, fenceToken, workerId);
        PortabilityOperation operation = operationRepository.findById(operationId).orElseThrow();
        if (operation.businessStatus().isTerminal()) {
            return jobRepository.markSucceededIfOwned(jobId, fenceToken, workerId, clock.instant())
                    == 1;
        }
        return rejectWithFenceLocked(
                operation, reason, jobId, fenceToken, workerId, clock.instant());
    }

    private boolean rejectWithFenceLocked(
            PortabilityOperation operation,
            String reason,
            UUID jobId,
            long fenceToken,
            String workerId,
            Instant now) {
        List<ReceivingAccount> originalAccounts = new ArrayList<>();
        for (String externalId : operation.externalInstallmentIds()) {
            InstallmentSnapshot installment =
                    installmentRepository.findByExternalId(externalId).orElseThrow();
            originalAccounts.add(installment.effectiveAccount());
        }

        operation.reject(reason, now);
        int idx = 0;
        for (String externalId : operation.externalInstallmentIds()) {
            InstallmentSnapshot installment =
                    installmentRepository.findByExternalId(externalId).orElseThrow();
            installment.release();
            installmentRepository.save(installment);
            operationRepository.releaseReservation(operation.id(), externalId, now);
            InstallmentSnapshot after =
                    installmentRepository.findByExternalId(externalId).orElseThrow();
            ReceivingAccount original = originalAccounts.get(idx++);
            ReceivingAccount effective = after.effectiveAccount();
            if (!original.bank().equals(effective.bank())
                    || !original.agency().equals(effective.agency())
                    || !original.account().equals(effective.account())) {
                throw new IllegalStateException("Effective account must not change on rejection");
            }
        }
        // SQS_11_IDEMPOTENT_REJECT — duplicata da mensagem não reabre efeito financeiro.
        int updated = operationRepository.saveOutcomeIfPending(operation, BusinessStatus.PENDENTE);
        if (updated == 0) {
            throw new StaleFenceException("Operation left PENDENTE concurrently");
        }
        if (jobRepository.markSucceededIfOwned(jobId, fenceToken, workerId, now) != 1) {
            throw new StaleFenceException("Fence lost after financial reject");
        }
        telemetry.operationRejected();
        log.atInfo()
                .addKeyValue(LogFields.EVENT, LogEvents.PORTABILITY_REJECTED)
                .addKeyValue(LogFields.REJECTION_REASON, reason)
                .log("Portability rejected");
        return true;
    }

    private String cutoffViolation(PortabilityOperation operation) {
        int cutoffDays = Math.max(0, portabilityProperties.getCutoffDaysBeforeDiscount());
        LocalDate today = LocalDate.ofInstant(clock.instant(), clock.getZone());
        LocalDate minExclusive = today.plusDays(cutoffDays - 1L);
        for (String externalId : operation.externalInstallmentIds()) {
            InstallmentSnapshot installment =
                    installmentRepository.findByExternalId(externalId).orElseThrow();
            if (!installment.discountDate().isAfter(minExclusive)) {
                return "Data de corte D-" + cutoffDays + " ultrapassada: " + externalId;
            }
        }
        return null;
    }

    /**
     * Appends a sanitized integration failure only while the fence is owned and the operation is
     * still non-terminal — never regresses financial status.
     */
    @Transactional
    public boolean recordIntegrationFailureWithFence(
            UUID operationId,
            UUID jobId,
            long fenceToken,
            String workerId,
            String sanitizedDescription) {
        if (!jobRepository.lockOwnedFence(jobId, fenceToken, workerId)) {
            return false;
        }
        PortabilityOperation operation = operationRepository.findById(operationId).orElseThrow();
        if (operation.businessStatus().isTerminal()) {
            return false;
        }
        Instant now = clock.instant();
        operation.recordTechnicalEvent("INTEGRATION_FAILURE", sanitizedDescription, now);
        return operationRepository.appendEventsIfNonTerminal(operation) == 1;
    }

    private void lockFenceOrThrow(UUID jobId, long fenceToken, String workerId) {
        if (!jobRepository.lockOwnedFence(jobId, fenceToken, workerId)) {
            throw new StaleFenceException("Job fence no longer owned by worker");
        }
    }
}
