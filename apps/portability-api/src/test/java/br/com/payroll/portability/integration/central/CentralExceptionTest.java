package br.com.payroll.portability.integration.central;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CentralExceptionTest {

    @Test
    void businessRejectionOnlyFor403And409() {
        assertTrue(
                new CentralException("Unauthorized agreement", false, 403).isBusinessRejection());
        assertTrue(new CentralException("Installment not open", false, 409).isBusinessRejection());
        assertFalse(new CentralException("invalid signature", false, 401).isBusinessRejection());
        assertFalse(new CentralException("bad request", false, 400).isBusinessRejection());
        assertFalse(new CentralException("down", true, 503).isBusinessRejection());
    }

    @Test
    void http401MapsToHmacFailureCode() {
        CentralException ex = new CentralException("invalid signature", false, 401);
        assertEquals(IntegrationFailureCode.HMAC_FAILURE, ex.failureCode());
        assertTrue(ex.isPermanentFailure());
    }
}
