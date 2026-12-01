package br.com.payroll.portability.portability.domain;

import java.util.Objects;
import java.util.regex.Pattern;

public record ReceivingAccount(String bank, String agency, String account) {

    private static final Pattern BANK_CODE = Pattern.compile("\\d{3}");
    private static final Pattern AGENCY = Pattern.compile("\\d{1,6}");

    /** Conta numérica com dígito verificador opcional (ex.: 56789-0). */
    private static final Pattern ACCOUNT = Pattern.compile("\\d{1,12}(-[\\dX])?");

    public ReceivingAccount {
        Objects.requireNonNull(bank, "bank");
        Objects.requireNonNull(agency, "agency");
        Objects.requireNonNull(account, "account");
        if (bank.isBlank() || agency.isBlank() || account.isBlank()) {
            throw new IllegalArgumentException("Receiving account fields must not be blank");
        }
        if (!BANK_CODE.matcher(bank).matches()) {
            throw new IllegalArgumentException("Código do banco deve ter 3 dígitos");
        }
        if (!AGENCY.matcher(agency).matches()) {
            throw new IllegalArgumentException("Agência deve ser numérica");
        }
        if (!ACCOUNT.matcher(account).matches()) {
            throw new IllegalArgumentException(
                    "Conta deve ser numérica com dígito verificador opcional");
        }
    }

    public String redactedAccount() {
        if (account.length() <= 4) {
            return "****";
        }
        return "****" + account.substring(account.length() - 4);
    }
}
