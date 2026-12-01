package br.com.payroll.portability.shared.domain;

/** Resource missing — mapped to HTTP 404 by the web adapter. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
