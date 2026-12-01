package br.com.payroll.portability.schedule.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.payroll.portability.beneficiary.application.BeneficiaryRepository;
import br.com.payroll.portability.consent.application.ConsentRepository;
import br.com.payroll.portability.consent.domain.Consent;
import br.com.payroll.portability.consent.domain.ConsentStatus;
import br.com.payroll.portability.integration.central.CentralAgendaItem;
import br.com.payroll.portability.integration.central.CentralException;
import br.com.payroll.portability.integration.central.CentralGateway;
import br.com.payroll.portability.schedule.domain.InstallmentSnapshot;
import br.com.payroll.portability.schedule.domain.InstallmentStatus;
import br.com.payroll.portability.shared.domain.DomainException;
import br.com.payroll.portability.shared.domain.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class SyncAgendaServiceTest {

    @Mock BeneficiaryRepository beneficiaryRepository;
    @Mock ConsentRepository consentRepository;
    @Mock InstallmentRepository installmentRepository;
    @Mock CentralGateway centralGateway;
    @Mock TransactionTemplate tx;

    private SyncAgendaService service;
    private final UUID beneficiaryId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

    @BeforeEach
    void setUp() {
        service =
                new SyncAgendaService(
                        beneficiaryRepository,
                        consentRepository,
                        installmentRepository,
                        centralGateway,
                        tx);
    }

    private void runTxInline() {
        Mockito.doAnswer(
                        invocation -> {
                            @SuppressWarnings("unchecked")
                            Consumer<TransactionStatus> action = invocation.getArgument(0);
                            action.accept(Mockito.mock(TransactionStatus.class));
                            return null;
                        })
                .when(tx)
                .executeWithoutResult(any());
    }

    @Test
    void unknownBeneficiaryReturns404() {
        when(beneficiaryRepository.findIdByExternalRef("ben-x")).thenReturn(Optional.empty());
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class, () -> service.agenda("ben-x", "corr-1"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void missingConsentReturns403() {
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(false);
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class, () -> service.agenda("ben-1", "corr-1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void centralForbiddenMapsTo403() {
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        when(centralGateway.fetchAgenda("ben-1", "corr-1"))
                .thenThrow(new CentralException("denied", false, 403));
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class, () -> service.agenda("ben-1", "corr-1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void transientCentralFailurePropagates() {
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        when(centralGateway.fetchAgenda("ben-1", "corr-1"))
                .thenThrow(new CentralException("down", true, 503));
        assertThrows(CentralException.class, () -> service.agenda("ben-1", "corr-1"));
    }

    @Test
    void permanentCentralFailureBecomesDomainException() {
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        when(centralGateway.fetchAgenda("ben-1", "corr-1"))
                .thenThrow(new CentralException("bad", false, 400));
        assertThrows(DomainException.class, () -> service.agenda("ben-1", "corr-1"));
    }

    @Test
    void persistsRefreshForOpenInstallment() {
        runTxInline();
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        CentralAgendaItem open =
                new CentralAgendaItem(
                        "parcela-1",
                        "conv-1",
                        new BigDecimal("10.00"),
                        LocalDate.of(2026, 12, 1),
                        "OPEN");
        CentralAgendaItem unauthorized =
                new CentralAgendaItem(
                        "parcela-2",
                        "conv-2",
                        new BigDecimal("20.00"),
                        LocalDate.of(2026, 12, 2),
                        "OPEN");
        when(centralGateway.fetchAgenda("ben-1", "corr-1")).thenReturn(List.of(open, unauthorized));
        when(consentRepository.findAccepted(beneficiaryId, "conv-1"))
                .thenReturn(Optional.of(acceptedConsent("conv-1")));
        when(consentRepository.findAccepted(beneficiaryId, "conv-2")).thenReturn(Optional.empty());

        InstallmentSnapshot existingOpen =
                new InstallmentSnapshot(
                        UUID.randomUUID(),
                        "parcela-1",
                        beneficiaryId,
                        "conv-1",
                        Money.of(new BigDecimal("9.00")),
                        LocalDate.of(2026, 11, 1),
                        InstallmentStatus.OPEN);
        when(installmentRepository.findByExternalId("parcela-1"))
                .thenReturn(Optional.of(existingOpen));
        when(consentRepository.listAcceptedAgreementIds(beneficiaryId))
                .thenReturn(List.of("conv-1"));

        List<Map<String, Object>> response = service.agenda("ben-1", "corr-1");
        assertEquals(1, response.size());
        assertEquals("parcela-1", response.get(0).get("parcelaId"));
        assertEquals("OPEN", response.get(0).get("status"));
        verify(installmentRepository).updateOpenAgendaAttributes(any());
        verify(installmentRepository, never()).save(any());
        verify(installmentRepository)
                .markOpenUnavailableExcept(eq(beneficiaryId), eq("conv-1"), any());
    }

    @Test
    void savesMissingInstallmentSnapshot() {
        runTxInline();
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        CentralAgendaItem item =
                new CentralAgendaItem(
                        "parcela-new",
                        "conv-1",
                        new BigDecimal("15.50"),
                        LocalDate.of(2026, 12, 5),
                        "OPEN");
        when(centralGateway.fetchAgenda(eq("ben-1"), eq("corr-1"))).thenReturn(List.of(item));
        when(consentRepository.findAccepted(beneficiaryId, "conv-1"))
                .thenReturn(Optional.of(acceptedConsent("conv-1")));
        when(installmentRepository.findByExternalId("parcela-new")).thenReturn(Optional.empty());
        when(consentRepository.listAcceptedAgreementIds(beneficiaryId))
                .thenReturn(List.of("conv-1"));

        List<Map<String, Object>> response = service.agenda("ben-1", "corr-1");
        assertEquals(1, response.size());
        verify(installmentRepository).save(any(InstallmentSnapshot.class));
        verify(installmentRepository)
                .markOpenUnavailableExcept(eq(beneficiaryId), eq("conv-1"), any());
    }

    @Test
    void exposesLocalReservedStatusInsteadOfCentralOpen() {
        runTxInline();
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        CentralAgendaItem open =
                new CentralAgendaItem(
                        "parcela-1",
                        "conv-1",
                        new BigDecimal("10.00"),
                        LocalDate.of(2026, 12, 1),
                        "OPEN");
        when(centralGateway.fetchAgenda("ben-1", "corr-1")).thenReturn(List.of(open));
        when(consentRepository.findAccepted(beneficiaryId, "conv-1"))
                .thenReturn(Optional.of(acceptedConsent("conv-1")));
        when(consentRepository.listAcceptedAgreementIds(beneficiaryId))
                .thenReturn(List.of("conv-1"));
        InstallmentSnapshot reserved =
                new InstallmentSnapshot(
                        UUID.randomUUID(),
                        "parcela-1",
                        beneficiaryId,
                        "conv-1",
                        Money.of(new BigDecimal("10.00")),
                        LocalDate.of(2026, 12, 1),
                        InstallmentStatus.RESERVED);
        when(installmentRepository.findByExternalId("parcela-1")).thenReturn(Optional.of(reserved));

        List<Map<String, Object>> response = service.agenda("ben-1", "corr-1");
        assertEquals("RESERVED", response.get(0).get("status"));
    }

    @Test
    void restoresUnavailableWhenParcelReappears() {
        runTxInline();
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        CentralAgendaItem open =
                new CentralAgendaItem(
                        "parcela-1",
                        "conv-1",
                        new BigDecimal("12.00"),
                        LocalDate.of(2026, 12, 15),
                        "OPEN");
        when(centralGateway.fetchAgenda("ben-1", "corr-1")).thenReturn(List.of(open));
        when(consentRepository.findAccepted(beneficiaryId, "conv-1"))
                .thenReturn(Optional.of(acceptedConsent("conv-1")));
        when(consentRepository.listAcceptedAgreementIds(beneficiaryId))
                .thenReturn(List.of("conv-1"));
        InstallmentSnapshot unavailable =
                new InstallmentSnapshot(
                        UUID.randomUUID(),
                        "parcela-1",
                        beneficiaryId,
                        "conv-1",
                        Money.of(new BigDecimal("10.00")),
                        LocalDate.of(2026, 11, 1),
                        InstallmentStatus.UNAVAILABLE);
        when(installmentRepository.findByExternalId("parcela-1"))
                .thenReturn(Optional.of(unavailable));

        service.agenda("ben-1", "corr-1");
        verify(installmentRepository).restoreUnavailableToOpen(any(InstallmentSnapshot.class));
        verify(installmentRepository)
                .markOpenUnavailableExcept(eq(beneficiaryId), eq("conv-1"), any());
    }

    @Test
    void emptyAuthorizedAgendaSkipsUnavailableWipe() {
        runTxInline();
        when(beneficiaryRepository.findIdByExternalRef("ben-1"))
                .thenReturn(Optional.of(beneficiaryId));
        when(consentRepository.hasAcceptedConsent(beneficiaryId)).thenReturn(true);
        when(centralGateway.fetchAgenda("ben-1", "corr-1")).thenReturn(List.of());

        List<Map<String, Object>> response = service.agenda("ben-1", "corr-1");
        assertEquals(0, response.size());
        verify(installmentRepository, never()).markOpenUnavailableExcept(any(), any(), any());
        verify(consentRepository, never()).listAcceptedAgreementIds(any());
    }

    private Consent acceptedConsent(String agreementId) {
        return Consent.reconstitute(
                UUID.randomUUID(),
                beneficiaryId,
                agreementId,
                "auth-1",
                ConsentStatus.ACCEPTED,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
    }
}
