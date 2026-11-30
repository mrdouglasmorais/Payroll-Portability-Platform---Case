package br.com.payroll.portability.consent.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.payroll.portability.shared.domain.DomainException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConsentTest {

    private final UUID beneficiaryId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void requestAcceptAndRejectLifecycle() {
        Consent consent = Consent.request(beneficiaryId, "conv-1", now);
        assertEquals(ConsentStatus.PENDING, consent.status());
        assertFalse(consent.allowsAgendaAccess());

        consent.accept("auth-1", now.plusSeconds(1));
        assertEquals(ConsentStatus.ACCEPTED, consent.status());
        assertEquals("auth-1", consent.authorizationId());
        assertTrue(consent.allowsAgendaAccess());
    }

    @Test
    void rejectPendingConsent() {
        Consent consent = Consent.request(beneficiaryId, "conv-1", now);
        consent.reject(now.plusSeconds(2));
        assertEquals(ConsentStatus.REJECTED, consent.status());
        assertFalse(consent.allowsAgendaAccess());
    }

    @Test
    void rejectsInvalidTransitionsAndBlankAgreement() {
        assertThrows(DomainException.class, () -> Consent.request(beneficiaryId, " ", now));

        Consent consent = Consent.request(beneficiaryId, "conv-1", now);
        consent.accept("auth-1", now);
        assertThrows(DomainException.class, () -> consent.accept("auth-2", now));
        assertThrows(DomainException.class, () -> consent.reject(now));

        Consent pending = Consent.request(beneficiaryId, "conv-2", now);
        assertThrows(DomainException.class, () -> pending.accept(" ", now));
    }

    @Test
    void revokeAcceptedConsent() {
        Consent consent = Consent.request(beneficiaryId, "conv-1", now);
        consent.accept("auth-1", now);
        consent.revoke(now.plusSeconds(5));
        assertEquals(ConsentStatus.REVOKED, consent.status());
        assertFalse(consent.allowsAgendaAccess());
        assertThrows(DomainException.class, () -> consent.revoke(now.plusSeconds(6)));
    }
}
