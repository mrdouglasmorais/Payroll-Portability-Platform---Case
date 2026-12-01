package br.com.payroll.portability.portability.adapter.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.payroll.portability.integration.central.CentralProperties;
import br.com.payroll.portability.integration.central.IntegrationFailureCode;
import br.com.payroll.portability.portability.application.FinalizeOperationService;
import br.com.payroll.portability.portability.application.PortabilityOperationRepository;
import br.com.payroll.portability.portability.application.ProcessingJob;
import br.com.payroll.portability.portability.application.ProcessingJobRepository;
import br.com.payroll.portability.portability.domain.TechnicalJobStatus;
import br.com.payroll.portability.shared.observability.PortabilityTelemetry;
import io.micrometer.observation.ObservationRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CentralPortabilityWorkerTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    @Mock ProcessingJobRepository jobRepository;
    @Mock PortabilityOperationRepository operationRepository;
    @Mock FinalizeOperationService finalizeOperationService;
    @Mock SubmitToCentralHandler submitHandler;
    @Mock PollCentralHandler pollHandler;
    @Mock PortabilityTelemetry telemetry;

    private CentralPortabilityWorker worker;

    @BeforeEach
    void setUp() {
        CentralProperties properties = new CentralProperties();
        properties.setMaxAttempts(3);
        properties.setPollDelay(Duration.ofMillis(10));
        properties.setMaxBackoff(Duration.ofSeconds(60));
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        ProcessingJobSupport support =
                new ProcessingJobSupport(
                        jobRepository, finalizeOperationService, properties, clock, telemetry);
        worker =
                new CentralPortabilityWorker(
                        jobRepository,
                        operationRepository,
                        submitHandler,
                        pollHandler,
                        support,
                        properties,
                        clock,
                        telemetry,
                        ObservationRegistry.create());
    }

    @Test
    void repositoryFailureAfterClaimReschedulesWithSameFence() {
        ProcessingJob job = claimedJob(0, 41L);
        when(operationRepository.findById(job.operationId()))
                .thenThrow(new IllegalStateException("db down"));

        worker.processClaimed(job);

        verify(finalizeOperationService)
                .recordIntegrationFailureWithFence(
                        eq(job.operationId()),
                        eq(job.id()),
                        eq(41L),
                        eq("worker-1"),
                        eq("db down"));
        verify(jobRepository)
                .reschedule(
                        eq(job.id()),
                        eq(41L),
                        eq(CentralPortabilityWorker.SUBMIT),
                        any(),
                        eq(1),
                        eq("db down"),
                        eq(IntegrationFailureCode.INTEGRATION_ERROR.name()),
                        eq(NOW));
        verify(jobRepository, never()).markExhausted(any(), anyLong(), any(), any(), any());
        verify(submitHandler, never()).handle(any());
    }

    @Test
    void repositoryFailureAfterClaimExhaustsAtAttemptLimit() {
        ProcessingJob job = claimedJob(2, 41L);
        when(operationRepository.findById(job.operationId()))
                .thenThrow(new IllegalStateException("db down"));

        worker.processClaimed(job);

        verify(jobRepository)
                .markExhausted(
                        eq(job.id()),
                        eq(41L),
                        eq("db down"),
                        eq(IntegrationFailureCode.INTEGRATION_ERROR.name()),
                        eq(NOW));
        verify(jobRepository, never())
                .reschedule(any(), anyLong(), any(), any(), anyInt(), any(), any(), any());
        verify(telemetry).jobExhausted();
        verify(submitHandler, never()).handle(any());
    }

    private static ProcessingJob claimedJob(int attemptCount, long fenceToken) {
        return new ProcessingJob(
                UUID.randomUUID(),
                UUID.randomUUID(),
                CentralPortabilityWorker.SUBMIT,
                TechnicalJobStatus.RUNNING,
                attemptCount,
                "worker-1",
                NOW.plusSeconds(30),
                fenceToken,
                NOW,
                null,
                null);
    }
}
