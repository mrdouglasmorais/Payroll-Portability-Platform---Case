package br.com.payroll.portability.shared.domain;

/** Access denied for the current business state — mapped to HTTP 403 by the web adapter. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
