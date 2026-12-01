package br.com.payroll.portability.portability.adapter.worker;

import br.com.payroll.portability.integration.central.CentralProperties;
import br.com.payroll.portability.integration.central.IntegrationFailureCode;
import br.com.payroll.portability.portability.application.FinalizeOperationService;
import br.com.payroll.portability.portability.application.ProcessingJob;
import br.com.payroll.portability.portability.application.ProcessingJobRepository;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import br.com.payroll.portability.shared.observability.PortabilityTelemetry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/** Shared reschedule / failure / reject paths for SUBMIT and POLL jobs. */
@Component
public class ProcessingJobSupport {

    private static final Logger log = LoggerFactory.getLogger(ProcessingJobSupport.class);

    private final ProcessingJobRepository jobRepository;
    private final FinalizeOperationService finalizeOperationService;
    private final CentralProperties properties;
    private final Clock clock;
    private final PortabilityTelemetry telemetry;

    public ProcessingJobSupport(
            ProcessingJobRepository jobRepository,
            FinalizeOperationService finalizeOperationService,
            CentralProperties properties,
            Clock clock,
            PortabilityTelemetry telemetry) {
        this.jobRepository = jobRepository;
        this.finalizeOperationService = finalizeOperationService;
        this.properties = properties;
        this.clock = clock;
        this.telemetry = telemetry;
    }

    /**
     * {@code SQS_08_DELAY_SECONDS} — reenviar com DelaySeconds (até 15 min) / Retry-After; evita
     * busy-poll. Alternativa: mensagem POLL separada na fila.
     */
    public void reschedulePoll(ProcessingJob job, String error, Duration delayOverride) {
        Duration delay = delayOverride == null ? properties.getPollDelay() : delayOverride;
        rescheduleAs(job, CentralPortabilityWorker.POLL, error, null, delay);
    }

    public void rescheduleAs(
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

    public void failTransient(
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

    public void failPermanent(ProcessingJob job, String error, IntegrationFailureCode code) {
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
    public void rejectBusiness(ProcessingJob job, String reason) {
        String sanitized = reason == null || reason.isBlank() ? "Rejeitada pela Central" : reason;
        finalizeOperationService.rejectWithFence(
                job.operationId(), sanitized, job.id(), job.fenceToken(), owner(job));
        log.atInfo()
                .addKeyValue(LogFields.EVENT, LogEvents.PORTABILITY_REJECTED)
                .addKeyValue(LogFields.REJECTION_REASON, sanitized)
                .log("Central synchronous business rejection");
    }

    public static String owner(ProcessingJob job) {
        return job.leaseOwner() == null ? "" : job.leaseOwner();
    }

    public static String sanitizeError(String error) {
        if (error == null || error.isBlank()) {
            return "erro desconhecido";
        }
        String trimmed = error.replaceAll("[\\r\\n]+", " ").trim();
        return trimmed.length() > 240 ? trimmed.substring(0, 240) : trimmed;
    }
}
