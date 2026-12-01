package br.com.payroll.portability.portability.adapter.worker;

import br.com.payroll.portability.integration.central.CentralException;
import br.com.payroll.portability.integration.central.CentralGateway;
import br.com.payroll.portability.integration.central.CentralProperties;
import br.com.payroll.portability.integration.central.CentralStatus;
import br.com.payroll.portability.integration.central.IntegrationFailureCode;
import br.com.payroll.portability.portability.application.FinalizeOperationService;
import br.com.payroll.portability.portability.application.PortabilityOperationRepository;
import br.com.payroll.portability.portability.application.ProcessingJob;
import br.com.payroll.portability.portability.application.ProcessingJobRepository;
import br.com.payroll.portability.portability.domain.PortabilityOperation;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/** Poll Central status and finalize confirmed / rejected outcomes. */
@Component
public class PollCentralHandler {

    private static final Logger log = LoggerFactory.getLogger(PollCentralHandler.class);

    private final PortabilityOperationRepository operationRepository;
    private final ProcessingJobRepository jobRepository;
    private final FinalizeOperationService finalizeOperationService;
    private final CentralGateway centralGateway;
    private final CentralProperties properties;
    private final Clock clock;
    private final ProcessingJobSupport support;

    public PollCentralHandler(
            PortabilityOperationRepository operationRepository,
            ProcessingJobRepository jobRepository,
            FinalizeOperationService finalizeOperationService,
            CentralGateway centralGateway,
            CentralProperties properties,
            Clock clock,
            ProcessingJobSupport support) {
        this.operationRepository = operationRepository;
        this.jobRepository = jobRepository;
        this.finalizeOperationService = finalizeOperationService;
        this.centralGateway = centralGateway;
        this.properties = properties;
        this.clock = clock;
        this.support = support;
    }

    public String handle(ProcessingJob job) {
        PortabilityOperation operation =
                operationRepository.findById(job.operationId()).orElseThrow();
        if (operation.businessStatus().isTerminal()) {
            jobRepository.markSucceededIfOwned(
                    job.id(), job.fenceToken(), ProcessingJobSupport.owner(job), clock.instant());
            return "already_terminal";
        }

        Instant now = clock.instant();
        if (operation.createdAt().plus(properties.getMaxPollDuration()).isBefore(now)) {
            support.failPermanent(
                    job,
                    "POLL_DEADLINE_EXCEEDED: escalar para reconciliação",
                    IntegrationFailureCode.POLL_DEADLINE_EXCEEDED);
            return "poll_deadline";
        }

        String protocol = operation.centralProtocol();
        if (protocol == null || protocol.isBlank()) {
            support.rescheduleAs(
                    job,
                    CentralPortabilityWorker.SUBMIT,
                    "Protocolo ausente; reenviar",
                    null,
                    properties.getPollDelay());
            return "resubmit";
        }

        CentralStatus status;
        try {
            // SEQ_08_POLL_STATUS — Worker → Central: GET status (polling; sem webhook no contrato).
            status = centralGateway.pollStatus(protocol, operation.correlationId());
        } catch (CentralException ex) {
            MDC.put(LogFields.ATTEMPT, String.valueOf(job.attemptCount() + 1));
            log.atWarn()
                    .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_CALL_FAILED)
                    .addKeyValue(
                            LogFields.ERROR_CODE, IntegrationFailureCode.fromCentral(ex).name())
                    .addKeyValue(LogFields.PROTOCOL, protocol)
                    .log("Central poll failed");
            throw ex;
        }

        // SEQ_09_CENTRAL_OUTCOME — Central → Worker: PENDENTE (reagenda) ou terminal
        // (confirma/rejeita).
        if (status.awaiting()) {
            Duration delay =
                    status.retryAfter() != null && !status.retryAfter().isZero()
                            ? status.retryAfter()
                            : properties.getPollDelay();
            log.atInfo()
                    .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_POLL_PENDING)
                    .addKeyValue(LogFields.PROTOCOL, protocol)
                    .log("Central still pending");
            support.reschedulePoll(job, null, delay);
            return "pending";
        }

        if ("CONFIRMADA".equals(status.status())) {
            // SEQ_10_CONFIRM_AUDIT — Worker → Postgres: confirma + auditoria; conta efetiva só
            // aqui.
            finalizeOperationService.confirmWithFence(
                    operation.id(), job.id(), job.fenceToken(), ProcessingJobSupport.owner(job));
            return "confirmed";
        }
        if ("REJEITADA".equals(status.status())) {
            String reason =
                    status.motivoRejeicao() == null || status.motivoRejeicao().isBlank()
                            ? "Rejeitada pela Central"
                            : status.motivoRejeicao();
            // SEQ_11_REJECT_AUDIT — Worker → Postgres: rejeita + auditoria; conta efetiva anterior
            // preservada.
            finalizeOperationService.rejectWithFence(
                    operation.id(),
                    reason,
                    job.id(),
                    job.fenceToken(),
                    ProcessingJobSupport.owner(job));
            return "rejected";
        }

        support.failTransient(
                job,
                "Status inesperado da Central: " + status.status(),
                IntegrationFailureCode.INTEGRATION_ERROR,
                null);
        return "unexpected_status";
    }
}
