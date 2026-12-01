package br.com.payroll.portability.portability.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ReceivingAccountTest {

    @Test
    void acceptsNumericBankAgencyAndOptionalCheckDigit() {
        assertDoesNotThrow(() -> new ReceivingAccount("001", "1234", "56789-0"));
        assertDoesNotThrow(() -> new ReceivingAccount("341", "1", "123456789012"));
    }

    @Test
    void rejectsInvalidFormats() {
        assertThrows(IllegalArgumentException.class, () -> new ReceivingAccount("1", "1234", "1"));
        assertThrows(IllegalArgumentException.class, () -> new ReceivingAccount("001", "12A", "1"));
        assertThrows(
                IllegalArgumentException.class, () -> new ReceivingAccount("001", "1234", "abc"));
    }
}
