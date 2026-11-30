package br.com.payroll.portability.integration.integrity;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Canonical HMAC strings — must match docs/architecture/hmac-canonical.md and Central. */
public final class HmacCanonical {

    private HmacCanonical() {}

    public static String requestString(
            String method,
            String path,
            String query,
            byte[] body,
            String timestamp,
            String nonce,
            String keyId,
            String correlationId,
            String idempotencyKey) {
        return String.join(
                "\n",
                Objects.requireNonNull(method).toUpperCase(),
                nullToEmpty(path),
                nullToEmpty(query),
                Hashing.sha256Hex(body),
                nullToEmpty(timestamp),
                nullToEmpty(nonce),
                nullToEmpty(keyId),
                nullToEmpty(correlationId),
                nullToEmpty(idempotencyKey));
    }

    public static String responseString(
            String method,
            String path,
            String query,
            byte[] body,
            String timestamp,
            String nonce,
            String keyId,
            String correlationId,
            String requestNonce,
            int statusCode) {
        return String.join(
                "\n",
                Objects.requireNonNull(method).toUpperCase(),
                nullToEmpty(path),
                nullToEmpty(query),
                Hashing.sha256Hex(body),
                nullToEmpty(timestamp),
                nullToEmpty(nonce),
                nullToEmpty(keyId),
                nullToEmpty(correlationId),
                nullToEmpty(requestNonce),
                Integer.toString(statusCode));
    }

    public static byte[] utf8(String value) {
        return value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
