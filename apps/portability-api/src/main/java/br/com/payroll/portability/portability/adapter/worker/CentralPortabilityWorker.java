package br.com.payroll.portability.portability.adapter.worker;

import br.com.payroll.portability.beneficiary.application.BeneficiaryRepository;
import br.com.payroll.portability.integration.central.CentralException;
import br.com.payroll.portability.integration.central.CentralGateway;
import br.com.payroll.portability.integration.central.CentralPortabilityRequest;
import br.com.payroll.portability.integration.central.CentralProperties;
import br.com.payroll.portability.integration.central.CentralStatus;
import br.com.payroll.portability.integration.central.IntegrationFailureCode;
import br.com.payroll.portability.portability.application.FinalizeOperationService;
import br.com.payroll.portability.portability.application.PortabilityOperationRepository;
import br.com.payroll.portability.portability.application.ProcessingJob;
import br.com.payroll.portability.portability.application.ProcessingJobRepository;
import br.com.payroll.portability.portability.application.StaleFenceException;
import br.com.payroll.portability.portability.domain.PortabilityOperation;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import br.com.payroll.portability.shared.observability.PortabilityLog;
import br.com.payroll.portability.shared.observability.PortabilityTelemetry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Worker que hoje faz polling de {@code processing_jobs} (lease + SKIP LOCKED).
 *
 * <p>{@code SQS_06_CONSUMER_ENTRY} — ponto certo da fila: substituir o claim periódico por
 * {@code @SqsListener} (SUBMIT/POLL). Outbox continua no create; relay publica na SQS. Não mova a
 * fila para antes do create — ver {@code SQS_START} / {@code SQS_01_NO_QUEUE_BEFORE_CREATE}.
 */
@Component
public class CentralPortabilityWorker {

    public static final String SUBMIT = "SUBMIT_TO_CENTRAL";
    public static final String POLL = "POLL_CENTRAL";

    private static final Logger log = LoggerFactory.getLogger(CentralPortabilityWorker.class);

    private final ProcessingJobRepository jobRepository;
    private final PortabilityOperationRepository operationRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final FinalizeOperationService finalizeOperationService;
    private final CentralGateway centralGateway;
    private final CentralProperties properties;
    private final Clock clock;
    private final PortabilityTelemetry telemetry;
    private final ObservationRegistry observationRegistry;
    private final String workerId = "worker-" + UUID.randomUUID();

    public CentralPortabilityWorker(
            ProcessingJobRepository jobRepository,
            PortabilityOperationRepository operationRepository,
            BeneficiaryRepository beneficiaryRepository,
            FinalizeOperationService finalizeOperationService,
            CentralGateway centralGateway,
            CentralProperties properties,
            Clock clock,
            PortabilityTelemetry telemetry,
            ObservationRegistry observationRegistry) {
        this.jobRepository = jobRepository;
        this.operationRepository = operationRepository;
        this.beneficiaryRepository = beneficiaryRepository;
        this.finalizeOperationService = finalizeOperationService;
        this.centralGateway = centralGateway;
        this.properties = properties;
        this.clock = clock;
        this.telemetry = telemetry;
        this.observationRegistry = observationRegistry;
    }

    /**
     * {@code SQS_06_CONSUMER_ENTRY} — breakpoint: entrada do consumidor.
     *
     * <p>Hoje: poll do outbox. Com SQS: vira {@code @SqsListener} após relay. Práticas: {@code
     * WaitTimeSeconds=20}, batch 10, visibility timeout &gt; processamento (~7s+;
     * ChangeMessageVisibility se POLL alongar). Limite concorrência; autoscale por {@code
     * ApproximateNumberOfMessagesVisible}. Standard + idempotência no banco (preferido); FIFO
     * {@code MessageGroupId=operationId} só se ordem rígida.
     */
    @Scheduled(fixedDelayString = "${app.central.worker-tick:PT1S}")
    public void tick() {
        if (!properties.isWorkerEnabled()) {
            return;
        }
        Instant now = clock.instant();
        Instant leaseUntil = now.plus(properties.getLeaseDuration());
        // SQS_05_RELAY_OR_CLAIM — leaseUntil ≈ visibility timeout (mensagem invisível enquanto
        // processa).
        jobRepository
                .claimNext(workerId, now, leaseUntil)
                .ifPresent(
                        job -> {
                            telemetry.jobClaimed();
                            processClaimed(job);
                        });
    }

    /** {@code SQS_07_CONSUMER_HANDLER} — corpo do @SqsListener; at-least-once ⇒ idempotente. */
    void processClaimed(ProcessingJob job) {
        Observation observation =
                Observation.createNotStarted("portability.job", observationRegistry)
                        .lowCardinalityKeyValue("job.type", job.jobType())
                        // Span attrs only (not metric labels) — enables Tempo TraceQL by
                        // correlation.id
                        .highCardinalityKeyValue("operation.id", job.operationId().toString());
        observation.start();
        String outcome = "error";
        try (Observation.Scope scope = observation.openScope()) {
            putJobMdc(job);
            try {
                // After claim: a read failure must reschedule or exhaust. Outside this handler
                // the job stays RUNNING and claim does not increment attempts.
                operationRepository
                        .findById(job.operationId())
                        .ifPresent(
                                op -> {
                                    putCorrelationMdc(op.correlationId());
                                    if (op.correlationId() != null
                                            && !op.correlationId().isBlank()) {
                                        observation.highCardinalityKeyValue(
                                                "correlation.id", op.correlationId());
                                    }
                                });
                if (SUBMIT.equals(job.jobType())) {
                    outcome = submit(job);
                } else if (POLL.equals(job.jobType())) {
                    outcome = poll(job);
                } else {
                    failTransient(
                            job,
                            "Tipo de job desconhecido: " + job.jobType(),
                            IntegrationFailureCode.INTEGRATION_ERROR,
                            null);
                    outcome = "unknown_type";
                }
            } catch (StaleFenceException ex) {
                telemetry.staleFence();
                PortabilityLog.warn(
                        log, LogEvents.JOB_FENCE_STALE, "Stale fence; skipping financial mutation");
                outcome = "stale_fence";
            } catch (CentralException ex) {
                // Business 403/409 → REJEITADA only on SUBMIT. HMAC/auth is 401 (never here).
                // On POLL, client errors stay technical — Central terminal status is SoT.
                if (SUBMIT.equals(job.jobType()) && ex.isBusinessRejection()) {
                    telemetry.centralPermanentFailure();
                    rejectBusiness(job, sanitizeError(ex.getMessage()));
                    outcome = "business_rejection";
                } else if (ex.isPermanentFailure()) {
                    telemetry.centralPermanentFailure();
                    failPermanent(
                            job,
                            "Erro permanente da Central: " + ex.getMessage(),
                            IntegrationFailureCode.fromCentral(ex)
                                            == IntegrationFailureCode.HMAC_FAILURE
                                    ? IntegrationFailureCode.HMAC_FAILURE
                                    : IntegrationFailureCode.PERMANENT_CENTRAL_ERROR);
                    outcome = "permanent_failure";
                } else {
                    telemetry.centralTransientFailure();
                    failTransient(
                            job,
                            sanitizeError(ex.getMessage()),
                            IntegrationFailureCode.fromCentral(ex),
                            ex.retryAfter());
                    outcome = "transient_failure";
                }
            } catch (RuntimeException ex) {
                log.atWarn()
                        .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_CALL_FAILED)
                        .setCause(ex)
                        .log("Worker failure");
                failTransient(
                        job,
                        sanitizeError(ex.getMessage()),
                        IntegrationFailureCode.INTEGRATION_ERROR,
                        null);
                outcome = "runtime_failure";
            } finally {
                clearJobMdc();
            }
        } finally {
            observation.lowCardinalityKeyValue("outcome", outcome);
            observation.stop();
        }
    }

    private String submit(ProcessingJob job) {
        PortabilityOperation operation =
                operationRepository.findById(job.operationId()).orElseThrow();
        if (operation.centralProtocol() != null) {
            reschedulePoll(job, null, null);
            return "already_submitted";
        }

        // Cutoff only on the first SUBMIT attempt. On retries (e.g. lost 202 after Central
        // already accepted), always re-send with the same idempotency key and let Central
        // decide — rejecting locally would diverge if Central later confirms.
        if (job.attemptCount() == 0) {
            String cutoffViolation = finalizeOperationService.cutoffViolationReason(operation);
            if (cutoffViolation != null) {
                rejectBusiness(job, cutoffViolation);
                return "cutoff_rejected";
            }
        }

        String externalRef =
                beneficiaryRepository.findExternalRefById(operation.beneficiaryId()).orElseThrow();
        String idempotencyKey = jobRepository.findIdempotencyKey(operation.id()).orElseThrow();

        CentralPortabilityRequest request =
                new CentralPortabilityRequest(
                        externalRef,
                        new ArrayList<>(operation.externalInstallmentIds()),
                        operation.assigneeCreditor(),
                        operation.receivingAccount().bank(),
                        operation.receivingAccount().agency(),
                        operation.receivingAccount().account());

        try {
            // SEQ_06_SIGNED_SUBMIT — Worker → Central: POST assinado (fora da transação SQL do
            // create).
            String protocol =
                    centralGateway.submitPortability(
                            request, idempotencyKey, operation.correlationId());

            // SEQ_07_ATTACH_PROTOCOL — Central → Worker: 202 + protocolo; persistir só após aceite
            // verificado.
            finalizeOperationService.attachProtocolWithFence(
                    operation.id(), protocol, job.id(), job.fenceToken(), owner(job));
            log.atInfo()
                    .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_SUBMIT_ACCEPTED)
                    .addKeyValue(LogFields.PROTOCOL, protocol)
                    .log("Central accepted submit");
            reschedulePoll(job, null, null);
            return "submitted";
        } catch (CentralException ex) {
            MDC.put(LogFields.ATTEMPT, String.valueOf(job.attemptCount() + 1));
            log.atWarn()
                    .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_CALL_FAILED)
                    .addKeyValue(
                            LogFields.ERROR_CODE, IntegrationFailureCode.fromCentral(ex).name())
                    .log("Central submit failed");
            throw ex;
        }
    }

    private String poll(ProcessingJob job) {
        PortabilityOperation operation =
                operationRepository.findById(job.operationId()).orElseThrow();
        if (operation.businessStatus().isTerminal()) {
            jobRepository.markSucceededIfOwned(
                    job.id(), job.fenceToken(), owner(job), clock.instant());
            return "already_terminal";
        }

        Instant now = clock.instant();
        if (operation.createdAt().plus(properties.getMaxPollDuration()).isBefore(now)) {
            failPermanent(
                    job,
                    "POLL_DEADLINE_EXCEEDED: escalar para reconciliação",
                    IntegrationFailureCode.POLL_DEADLINE_EXCEEDED);
            return "poll_deadline";
        }

        String protocol = operation.centralProtocol();
        if (protocol == null || protocol.isBlank()) {
            rescheduleAs(
                    job, SUBMIT, "Protocolo ausente; reenviar", null, properties.getPollDelay());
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
            reschedulePoll(job, null, delay);
            return "pending";
        }

        if ("CONFIRMADA".equals(status.status())) {
            // SEQ_10_CONFIRM_AUDIT — Worker → Postgres: confirma + auditoria; conta efetiva só
            // aqui.
            finalizeOperationService.confirmWithFence(
                    operation.id(), job.id(), job.fenceToken(), owner(job));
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
                    operation.id(), reason, job.id(), job.fenceToken(), owner(job));
            return "rejected";
        }

        failTransient(
                job,
                "Status inesperado da Central: " + status.status(),
                IntegrationFailureCode.INTEGRATION_ERROR,
                null);
        return "unexpected_status";
    }

    /**
     * {@code SQS_08_DELAY_SECONDS} — reenviar com DelaySeconds (até 15 min) / Retry-After; evita
     * busy-poll. Alternativa: mensagem POLL separada na fila.
     */
    private void reschedulePoll(ProcessingJob job, String error, Duration delayOverride) {
        Duration delay = delayOverride == null ? properties.getPollDelay() : delayOverride;
        rescheduleAs(job, POLL, error, null, delay);
    }

    private void rescheduleAs(
            ProcessingJob job, String jobType, String error, String errorCode, Duration delay) {
        Instant now = clock.instant();
        jobRepository.reschedule(
                job.id(),
                job.fenceToken(),
                jobType,
                now.plus(delay),
                job.attemptCount(),
                error,
                errorCode,
                now);
    }

    private void failTransient(
            ProcessingJob job, String error, IntegrationFailureCode code, Duration retryAfter) {
        Instant now = clock.instant();
        int attempts = job.attemptCount() + 1;
        String sanitized = sanitizeError(error);
        finalizeOperationService.recordIntegrationFailureWithFence(
                job.operationId(), job.id(), job.fenceToken(), owner(job), sanitized);
        // SQS_09_DLQ_EXHAUSTED — maxReceiveCount → DLQ; EXHAUSTED = REQUIRES_REVIEW (≠ REJEITADA).
        if (attempts >= properties.getMaxAttempts()) {
            jobRepository.markExhausted(job.id(), job.fenceToken(), sanitized, code.name(), now);
            telemetry.jobExhausted();
            MDC.put(LogFields.ATTEMPT, String.valueOf(attempts));
            log.atError()
                    .addKeyValue(LogFields.EVENT, LogEvents.JOB_EXHAUSTED)
                    .addKeyValue(LogFields.ERROR_CODE, code.name())
                    .log("Job exhausted; requires review");
            return;
        }
        Duration backoff =
                retryAfter != null && !retryAfter.isNegative() && !retryAfter.isZero()
                        ? retryAfter
                        : JobBackoff.nextDelay(
                                properties.getPollDelay(), attempts, properties.getMaxBackoff());
        jobRepository.reschedule(
                job.id(),
                job.fenceToken(),
                job.jobType(),
                now.plus(backoff),
                attempts,
                sanitized,
                code.name(),
                now);
    }

    private void failPermanent(ProcessingJob job, String error, IntegrationFailureCode code) {
        Instant now = clock.instant();
        String sanitized = sanitizeError(error);
        finalizeOperationService.recordIntegrationFailureWithFence(
                job.operationId(), job.id(), job.fenceToken(), owner(job), sanitized);
        jobRepository.markExhausted(job.id(), job.fenceToken(), sanitized, code.name(), now);
        telemetry.jobExhausted();
        log.atError()
                .addKeyValue(LogFields.EVENT, LogEvents.JOB_EXHAUSTED)
                .addKeyValue(LogFields.ERROR_CODE, code.name())
                .log("Job permanently exhausted; requires review");
    }

    /**
     * Rejeição de negócio (403/409 na SUBMIT, ou corte local antes da SUBMIT) → REJEITADA + libera
     * reserva (≠ EXHAUSTED / ≠ HMAC 401).
     */
    private void rejectBusiness(ProcessingJob job, String reason) {
        String sanitized = reason == null || reason.isBlank() ? "Rejeitada pela Central" : reason;
        finalizeOperationService.rejectWithFence(
                job.operationId(), sanitized, job.id(), job.fenceToken(), owner(job));
        log.atInfo()
                .addKeyValue(LogFields.EVENT, LogEvents.PORTABILITY_REJECTED)
                .addKeyValue(LogFields.REJECTION_REASON, sanitized)
                .log("Central synchronous business rejection");
    }

    private static void putJobMdc(ProcessingJob job) {
        MDC.put(LogFields.OPERATION_ID, job.operationId().toString());
        MDC.put(LogFields.JOB_ID, job.id().toString());
        MDC.put(LogFields.ATTEMPT, String.valueOf(job.attemptCount()));
        MDC.put(LogFields.FENCE_TOKEN, String.valueOf(job.fenceToken()));
        MDC.put(LogFields.JOB_TYPE, job.jobType());
    }

    private static void putCorrelationMdc(String correlationId) {
        if (correlationId != null && !correlationId.isBlank()) {
            MDC.put(LogFields.CORRELATION_ID, correlationId);
        }
    }

    private static void clearJobMdc() {
        MDC.remove(LogFields.OPERATION_ID);
        MDC.remove(LogFields.JOB_ID);
        MDC.remove(LogFields.CORRELATION_ID);
        MDC.remove(LogFields.ATTEMPT);
        MDC.remove(LogFields.FENCE_TOKEN);
        MDC.remove(LogFields.JOB_TYPE);
    }

    private static String owner(ProcessingJob job) {
        return job.leaseOwner() == null ? "" : job.leaseOwner();
    }

    private static String sanitizeError(String error) {
        if (error == null || error.isBlank()) {
            return "erro desconhecido";
        }
        String trimmed = error.replaceAll("[\\r\\n]+", " ").trim();
        return trimmed.length() > 240 ? trimmed.substring(0, 240) : trimmed;
    }
}
