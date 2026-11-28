package br.com.payroll.portability.integration.integrity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.payroll.portability.integration.central.CentralProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HmacSignerTest {

    private HmacSigner signer;

    @BeforeEach
    void setUp() {
        CentralProperties properties = new CentralProperties();
        properties.setHmacSecret("unit-test-secret");
        properties.setHmacKeyId("unit-key");
        signer = new HmacSigner(properties);
    }

    @Test
    void keyIdComesFromProperties() {
        assertEquals("unit-key", signer.keyId());
    }

    @Test
    void signIsDeterministicAndVerifiable() {
        String canonical = "POST\n/x\n\nabc\n1\nn\nk\nc\n";
        String signature = signer.sign(canonical);
        assertEquals(64, signature.length());
        assertTrue(signer.verify(canonical, signature));
        assertTrue(signer.verify(canonical, signature.toUpperCase()));
    }

    @Test
    void verifyRejectsBlankTamperedOrWrongLength() {
        String canonical = "GET\n/y\n\n\n1\nn\nk\nc\n";
        String signature = signer.sign(canonical);
        assertFalse(signer.verify(canonical, null));
        assertFalse(signer.verify(canonical, " "));
        assertFalse(signer.verify(canonical, signature.substring(0, 10)));
        assertFalse(signer.verify(canonical, "0".repeat(64)));
    }
}
