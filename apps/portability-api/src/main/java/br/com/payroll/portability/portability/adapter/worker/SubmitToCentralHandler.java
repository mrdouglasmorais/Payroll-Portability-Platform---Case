package br.com.payroll.portability.portability.adapter.worker;

import br.com.payroll.portability.beneficiary.application.BeneficiaryRepository;
import br.com.payroll.portability.integration.central.CentralException;
import br.com.payroll.portability.integration.central.CentralGateway;
import br.com.payroll.portability.integration.central.CentralPortabilityRequest;
import br.com.payroll.portability.integration.central.IntegrationFailureCode;
import br.com.payroll.portability.portability.application.FinalizeOperationService;
import br.com.payroll.portability.portability.application.PortabilityOperationRepository;
import br.com.payroll.portability.portability.application.ProcessingJob;
import br.com.payroll.portability.portability.application.ProcessingJobRepository;
import br.com.payroll.portability.portability.domain.PortabilityOperation;
import br.com.payroll.portability.shared.observability.LogEvents;
import br.com.payroll.portability.shared.observability.LogFields;
import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/** First-attempt cutoff + signed SUBMIT + protocol attach. */
@Component
public class SubmitToCentralHandler {

    private static final Logger log = LoggerFactory.getLogger(SubmitToCentralHandler.class);

    private final PortabilityOperationRepository operationRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final ProcessingJobRepository jobRepository;
    private final FinalizeOperationService finalizeOperationService;
    private final CentralGateway centralGateway;
    private final ProcessingJobSupport support;

    public SubmitToCentralHandler(
            PortabilityOperationRepository operationRepository,
            BeneficiaryRepository beneficiaryRepository,
            ProcessingJobRepository jobRepository,
            FinalizeOperationService finalizeOperationService,
            CentralGateway centralGateway,
            ProcessingJobSupport support) {
        this.operationRepository = operationRepository;
        this.beneficiaryRepository = beneficiaryRepository;
        this.jobRepository = jobRepository;
        this.finalizeOperationService = finalizeOperationService;
        this.centralGateway = centralGateway;
        this.support = support;
    }

    public String handle(ProcessingJob job) {
        PortabilityOperation operation =
                operationRepository.findById(job.operationId()).orElseThrow();
        if (operation.centralProtocol() != null) {
            support.reschedulePoll(job, null, null);
            return "already_submitted";
        }

        // Cutoff only on the first SUBMIT attempt. On retries (e.g. lost 202 after Central
        // already accepted), always re-send with the same idempotency key and let Central
        // decide — rejecting locally would diverge if Central later confirms.
        if (job.attemptCount() == 0) {
            String cutoffViolation = finalizeOperationService.cutoffViolationReason(operation);
            if (cutoffViolation != null) {
                support.rejectBusiness(job, cutoffViolation);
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
                    operation.id(),
                    protocol,
                    job.id(),
                    job.fenceToken(),
                    ProcessingJobSupport.owner(job));
            log.atInfo()
                    .addKeyValue(LogFields.EVENT, LogEvents.CENTRAL_SUBMIT_ACCEPTED)
                    .addKeyValue(LogFields.PROTOCOL, protocol)
                    .log("Central accepted submit");
            support.reschedulePoll(job, null, null);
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
}
