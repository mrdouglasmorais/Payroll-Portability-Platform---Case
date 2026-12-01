package br.com.payroll.portability.consent.application;

import br.com.payroll.portability.beneficiary.application.BeneficiaryRepository;
import br.com.payroll.portability.consent.domain.Consent;
import br.com.payroll.portability.shared.domain.DomainException;
import br.com.payroll.portability.shared.domain.NotFoundException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Revokes a previously accepted local consent. Lab scope: does not call Central (no revoke API in
 * the simulator contract); agenda sync will stop returning that agreement's parcels.
 */
@Service
public class RevokeConsentService {

    private final BeneficiaryRepository beneficiaryRepository;
    private final ConsentRepository consentRepository;
    private final Clock clock;
    private final TransactionTemplate tx;

    public RevokeConsentService(
            BeneficiaryRepository beneficiaryRepository,
            ConsentRepository consentRepository,
            Clock clock,
            TransactionTemplate tx) {
        this.beneficiaryRepository = beneficiaryRepository;
        this.consentRepository = consentRepository;
        this.clock = clock;
        this.tx = tx;
    }

    public void revoke(String beneficiaryExternalRef, String agreementId) {
        if (beneficiaryExternalRef == null || beneficiaryExternalRef.isBlank()) {
            throw new DomainException("beneficiarioId é obrigatório");
        }
        if (agreementId == null || agreementId.isBlank()) {
            throw new DomainException("convenioId é obrigatório");
        }

        UUID beneficiaryId =
                beneficiaryRepository
                        .findIdByExternalRef(beneficiaryExternalRef)
                        .orElseThrow(() -> new NotFoundException("Beneficiário não encontrado"));

        tx.executeWithoutResult(
                status -> {
                    Consent consent =
                            consentRepository
                                    .findAccepted(beneficiaryId, agreementId)
                                    .orElseThrow(
                                            () ->
                                                    new NotFoundException(
                                                            "Não há consentimento aceito para o"
                                                                    + " convênio "
                                                                    + agreementId));
                    consent.revoke(clock.instant());
                    consentRepository.save(consent);
                });
    }
}
