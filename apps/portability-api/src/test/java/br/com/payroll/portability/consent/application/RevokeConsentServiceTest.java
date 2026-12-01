package br.com.payroll.portability.consent.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.payroll.portability.beneficiary.application.BeneficiaryRepository;
import br.com.payroll.portability.consent.domain.Consent;
import br.com.payroll.portability.consent.domain.ConsentStatus;
import br.com.payroll.portability.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
class RevokeConsentServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    @Mock BeneficiaryRepository beneficiaryRepository;
    @Mock ConsentRepository consentRepository;
    @Mock TransactionTemplate tx;

    private RevokeConsentService service;
    private final UUID beneficiaryId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

    @BeforeEach
    void setUp() {
        service =
                new RevokeConsentService(
                        beneficiaryRepository,
                        consentRepository,
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        tx);
        doAnswer(
                        invocation -> {
                            @SuppressWarnings("unchecked")
                            Consumer<TransactionStatus> action = invocation.getArgument(0);
                            action.accept(null);
                            return null;
                        })
                .when(tx)
                .executeWithoutResult(any());
    }

    @Test
    void revokesAcceptedConsent() {
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        Consent accepted = Consent.request(beneficiaryId, "conv-1", NOW.minusSeconds(10));
        accepted.accept("auth-1", NOW.minusSeconds(5));
        when(consentRepository.findAccepted(beneficiaryId, "conv-1"))
                .thenReturn(Optional.of(accepted));

        service.revoke("ben-1", "conv-1");

        ArgumentCaptor<Consent> captor = ArgumentCaptor.forClass(Consent.class);
        verify(consentRepository).save(captor.capture());
        assertEquals(ConsentStatus.REVOKED, captor.getValue().status());
    }

    @Test
    void missingAcceptedConsentIsNotFound() {
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.findAccepted(beneficiaryId, "conv-1")).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.revoke("ben-1", "conv-1"));
    }
}
