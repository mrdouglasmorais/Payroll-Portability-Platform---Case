package br.com.payroll.portability.portability.adapter.worker;

import br.com.payroll.portability.integration.central.CentralException;
import br.com.payroll.portability.integration.central.CentralProperties;
import br.com.payroll.portability.integration.central.IntegrationFailureCode;
import br.com.payroll.portability.portability.application.PortabilityOperationRepository;
import br.com.payroll.portability.portability.application.ProcessingJob;
import br.com.payroll.portability.portability.application.ProcessingJobRepository;
import br.com.payroll.portability.portability.application.StaleFenceException;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import br.com.payroll.portability.shared.observability.PortabilityLog;
import br.com.payroll.portability.shared.observability.PortabilityTelemetry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.time.Clock;
import java.time.Instant;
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
 *
 * <p>SUBMIT/POLL/falhas vivem em {@link SubmitToCentralHandler}, {@link PollCentralHandler} e
 * {@link ProcessingJobSupport}.
 */
@Component
public class CentralPortabilityWorker {

    public static final String SUBMIT = "SUBMIT_TO_CENTRAL";
    public static final String POLL = "POLL_CENTRAL";

    private static final Logger log = LoggerFactory.getLogger(CentralPortabilityWorker.class);

    private final ProcessingJobRepository jobRepository;
    private final PortabilityOperationRepository operationRepository;
    private final SubmitToCentralHandler submitHandler;
    private final PollCentralHandler pollHandler;
    private final ProcessingJobSupport support;
    private final CentralProperties properties;
    private final Clock clock;
    private final PortabilityTelemetry telemetry;
    private final ObservationRegistry observationRegistry;
    private final String workerId = "worker-" + UUID.randomUUID();

    public CentralPortabilityWorker(
            ProcessingJobRepository jobRepository,
            PortabilityOperationRepository operationRepository,
            SubmitToCentralHandler submitHandler,
            PollCentralHandler pollHandler,
            ProcessingJobSupport support,
            CentralProperties properties,
            Clock clock,
            PortabilityTelemetry telemetry,
            ObservationRegistry observationRegistry) {
        this.jobRepository = jobRepository;
        this.operationRepository = operationRepository;
        this.submitHandler = submitHandler;
        this.pollHandler = pollHandler;
        this.support = support;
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
                    outcome = submitHandler.handle(job);
                } else if (POLL.equals(job.jobType())) {
                    outcome = pollHandler.handle(job);
                } else {
                    support.failTransient(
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
                    support.rejectBusiness(
                            job, ProcessingJobSupport.sanitizeError(ex.getMessage()));
                    outcome = "business_rejection";
                } else if (ex.isPermanentFailure()) {
                    telemetry.centralPermanentFailure();
                    support.failPermanent(
                            job,
                            "Erro permanente da Central: " + ex.getMessage(),
                            IntegrationFailureCode.fromCentral(ex)
                                            == IntegrationFailureCode.HMAC_FAILURE
                                    ? IntegrationFailureCode.HMAC_FAILURE
                                    : IntegrationFailureCode.PERMANENT_CENTRAL_ERROR);
                    outcome = "permanent_failure";
                } else {
                    telemetry.centralTransientFailure();
                    support.failTransient(
                            job,
                            ProcessingJobSupport.sanitizeError(ex.getMessage()),
                            IntegrationFailureCode.fromCentral(ex),
                            ex.retryAfter());
                    outcome = "transient_failure";
                }
            } catch (RuntimeException ex) {
                log.atWarn()
                        .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_CALL_FAILED)
                        .setCause(ex)
                        .log("Worker failure");
                support.failTransient(
                        job,
                        ProcessingJobSupport.sanitizeError(ex.getMessage()),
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
}
