package br.com.payroll.portability.portability.application;

import br.com.payroll.portability.consent.application.ConsentRepository;
import br.com.payroll.portability.portability.domain.PortabilityCommand;
import br.com.payroll.portability.portability.domain.PortabilityOperation;
import br.com.payroll.portability.schedule.application.InstallmentRepository;
import br.com.payroll.portability.schedule.domain.InstallmentSnapshot;
import br.com.payroll.portability.schedule.domain.InstallmentStatus;
import br.com.payroll.portability.shared.domain.DomainException;
import br.com.payroll.portability.shared.domain.InstallmentConflictException;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import br.com.payroll.portability.shared.observability.PortabilityTelemetry;
import br.com.payroll.portability.shared.observability.SensitiveData;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Create síncrono da operação financeira.
 *
 * <p>{@code SQS_START} — índice dos marcadores (IntelliJ: Find in Files → {@code SQS_}):
 *
 * <ul>
 *   <li>{@code SQS_01_NO_QUEUE_BEFORE_CREATE} — este serviço (não publicar antes do commit)
 *   <li>{@code SQS_02_SYNC_RESERVE} — reserva síncrona → 409 imediato
 *   <li>{@code SQS_03_OUTBOX_SAME_TX} — INSERT {@code processing_jobs} na mesma TX
 *   <li>{@code SQS_04_HTTP_202_AFTER_COMMIT} — controller devolve operationId na hora
 *   <li>{@code SQS_05_RELAY_OR_CLAIM} — claim/SKIP LOCKED ≈ ReceiveMessage
 *   <li>{@code SQS_06_CONSUMER_ENTRY} — tick → futuro {@code @SqsListener}
 *   <li>{@code SQS_07_CONSUMER_HANDLER} — corpo do consumidor (idempotente)
 *   <li>{@code SQS_08_DELAY_SECONDS} — reagendar POLL / Retry-After
 *   <li>{@code SQS_09_DLQ_EXHAUSTED} — maxReceiveCount → DLQ / REQUIRES_REVIEW
 *   <li>{@code SQS_10_IDEMPOTENT_CONFIRM} — at-least-once no confirm
 *   <li>{@code SQS_11_IDEMPOTENT_REJECT} — at-least-once no reject
 * </ul>
 *
 * <p>{@code SEQ_START} — jornada as-is do diagrama de sequência ({@code overview.md} / Miro 22).
 * IntelliJ: Find in Files → {@code SEQ_}; XML em {@code
 * ide/intellij/portability-api-sequence.breakpoints.xml}.
 *
 * <ul>
 *   <li>{@code SEQ_01_OPTIN} — Operador autoriza na API
 *   <li>{@code SEQ_02_AGENDA} — Operador consulta a agenda na API
 *   <li>{@code SEQ_03_POST_IDEMPOTENCY} — Console → API: POST + Idempotency-Key
 *   <li>{@code SEQ_04_ATOMIC_COMMIT} — API → Postgres: operação + reserva + evento + job
 *   <li>{@code SEQ_05_HTTP_202} — API → Console: 202 + operationId
 *   <li>{@code SEQ_06_SIGNED_SUBMIT} — Worker → Central: POST assinado (fora da TX)
 *   <li>{@code SEQ_07_ATTACH_PROTOCOL} — Central → Worker: 202 + protocolo
 *   <li>{@code SEQ_08_POLL_STATUS} — Worker → Central: GET status
 *   <li>{@code SEQ_09_CENTRAL_OUTCOME} — Central → Worker: PENDENTE ou terminal
 *   <li>{@code SEQ_10_CONFIRM_AUDIT} — Worker → Postgres: confirma + auditoria
 *   <li>{@code SEQ_11_REJECT_AUDIT} — Worker → Postgres: rejeita + auditoria
 * </ul>
 *
 * <p>{@code SQS_01_NO_QUEUE_BEFORE_CREATE}: não publique mensagem antes (nem no meio) deste método.
 * Operador precisa de {@code 202 + operationId} ou {@code 409}. Reserva + operação + outbox na
 * mesma TX; a fila entra <em>depois</em> do commit via relay.
 */
@Service
public class CreatePortabilityService {

    public static final String IDEMPOTENCY_SCOPE = "portability-create";

    private static final Logger log = LoggerFactory.getLogger(CreatePortabilityService.class);

    private final ConsentRepository consentRepository;
    private final InstallmentRepository installmentRepository;
    private final PortabilityOperationRepository operationRepository;
    private final PortabilityProperties portabilityProperties;
    private final Clock clock;
    private final PortabilityTelemetry telemetry;

    public CreatePortabilityService(
            ConsentRepository consentRepository,
            InstallmentRepository installmentRepository,
            PortabilityOperationRepository operationRepository,
            PortabilityProperties portabilityProperties,
            Clock clock,
            PortabilityTelemetry telemetry) {
        this.consentRepository = consentRepository;
        this.installmentRepository = installmentRepository;
        this.operationRepository = operationRepository;
        this.portabilityProperties = portabilityProperties;
        this.clock = clock;
        this.telemetry = telemetry;
    }

    @Transactional
    public UUID create(PortabilityCommand command) {
        Optional<UUID> claimedOrExisting;
        try {
            claimedOrExisting =
                    operationRepository.claimIdempotencyOrFind(
                            IDEMPOTENCY_SCOPE, command.idempotencyKey(), command.requestHash());
        } catch (IdempotencyConflictException ex) {
            // correlationId lives in MDC — do not addKeyValue (ECS duplicate key).
            log.atWarn()
                    .addKeyValue(LogFields.EVENT, LogEvents.IDEMPOTENCY_CONFLICT)
                    .log("Idempotency key reused with different payload");
            throw ex;
        }
        if (claimedOrExisting.isPresent()) {
            log.atInfo()
                    .addKeyValue(LogFields.EVENT, LogEvents.IDEMPOTENCY_REPLAY)
                    .addKeyValue(LogFields.OPERATION_ID, claimedOrExisting.get().toString())
                    .log("Idempotent replay of create");
            return claimedOrExisting.get();
        }

        boolean claimOwned = true;
        try {
            if (!consentRepository.hasAcceptedConsent(command.beneficiaryId())) {
                throw new DomainException("Beneficiário sem consentimento aceito");
            }

            List<InstallmentSnapshot> installments =
                    installmentRepository
                            .findByExternalIds(command.externalInstallmentIds())
                            .stream()
                            .sorted(
                                    Comparator.comparing(
                                            InstallmentSnapshot::externalInstallmentId))
                            .toList();
            if (installments.size() != command.externalInstallmentIds().size()) {
                throw new DomainException("Uma ou mais parcelas não foram encontradas");
            }

            LocalDate today = LocalDate.ofInstant(clock.instant(), clock.getZone());
            int cutoffDays = Math.max(0, portabilityProperties.getCutoffDaysBeforeDiscount());
            // Eligible iff discountDate > today + (cutoffDays - 1). D-0 allows same day; D-1
            // requires future.
            LocalDate minExclusive = today.plusDays(cutoffDays - 1L);
            for (InstallmentSnapshot installment : installments) {
                if (!installment.beneficiaryId().equals(command.beneficiaryId())) {
                    throw new DomainException("Parcela não pertence ao beneficiário");
                }
                if (installment.status() != InstallmentStatus.OPEN) {
                    throw unavailableInstallment(
                            installment.externalInstallmentId(), installment.status());
                }
                if (installment.amount().amount().signum() == 0) {
                    throw new DomainException(
                            "Parcela com valor zero não é elegível: "
                                    + installment.externalInstallmentId());
                }
                if (!installment.discountDate().isAfter(minExclusive)) {
                    throw new DomainException(
                            "Data de desconto da parcela não é elegível (corte D-"
                                    + cutoffDays
                                    + "): "
                                    + installment.externalInstallmentId());
                }
                if (consentRepository
                        .findAccepted(command.beneficiaryId(), installment.agreementId())
                        .isEmpty()) {
                    throw new DomainException(
                            "Não há consentimento aceito para o convênio "
                                    + installment.agreementId());
                }
            }

            Instant now = clock.instant();
            PortabilityOperation operation =
                    PortabilityOperation.create(
                            command.beneficiaryId(),
                            command.assigneeCreditor(),
                            command.receivingAccount(),
                            command.externalInstallmentIds(),
                            command.correlationId(),
                            now);

            // Conditional UPDATE prevents lost races; loser maps to HTTP 409 (never 500).
            // SQS_02_SYNC_RESERVE — reserva síncrona/transacional; fila não absorve conflito (409
            // na hora).
            for (InstallmentSnapshot installment : installments) {
                if (installmentRepository.reserveIfOpen(installment.id()) != 1) {
                    InstallmentStatus current =
                            installmentRepository
                                    .findByExternalId(installment.externalInstallmentId())
                                    .map(InstallmentSnapshot::status)
                                    .orElse(InstallmentStatus.RESERVED);
                    throw unavailableInstallment(installment.externalInstallmentId(), current);
                }
            }

            // SEQ_04_ATOMIC_COMMIT — API → Postgres: operação + reserva + evento + job (atômico;
            // sem HTTP).
            // SQS_03_OUTBOX_SAME_TX — operação + eventos + processing_jobs na MESMA TX (ver
            // insertAtomicCreate).
            // Não chame SQS.sendMessage aqui — dual-write clássico (commit≠publish).
            operationRepository.insertAtomicCreate(operation);
            operationRepository.bindIdempotencyOperation(
                    IDEMPOTENCY_SCOPE, command.idempotencyKey(), operation.id());
            claimOwned = false;
            telemetry.operationCreated();
            log.atInfo()
                    .addKeyValue(LogFields.EVENT, LogEvents.PORTABILITY_CREATED)
                    .addKeyValue(LogFields.OPERATION_ID, operation.id().toString())
                    .addKeyValue(LogFields.RECEIVING_BANK, command.receivingAccount().bank())
                    .addKeyValue(
                            LogFields.RECEIVING_AGENCY_MASKED,
                            SensitiveData.maskAgency(command.receivingAccount().agency()))
                    .addKeyValue(
                            LogFields.RECEIVING_ACCOUNT_MASKED,
                            SensitiveData.maskAccount(command.receivingAccount().account()))
                    .log("Portability operation created");
            // Após @Transactional commit: relay publica outbox → SQS; hoje o consumidor é
            // @Scheduled+claim.
            return operation.id();
        } catch (InstallmentConflictException ex) {
            log.atWarn()
                    .addKeyValue(LogFields.EVENT, LogEvents.RESERVATION_CONFLICT)
                    .addKeyValue(LogFields.PARCELA_ID, ex.externalInstallmentId())
                    .log("Installment reservation conflict");
            throw ex;
        } finally {
            if (claimOwned) {
                operationRepository.releaseIdempotencyClaim(
                        IDEMPOTENCY_SCOPE, command.idempotencyKey());
            }
        }
    }

    private static InstallmentConflictException unavailableInstallment(
            String externalId, InstallmentStatus status) {
        if (status == InstallmentStatus.PORTED) {
            return InstallmentConflictException.alreadyPorted(externalId);
        }
        if (status == InstallmentStatus.RESERVED) {
            return InstallmentConflictException.alreadyReserved(externalId);
        }
        return InstallmentConflictException.unavailable(externalId);
    }
}
