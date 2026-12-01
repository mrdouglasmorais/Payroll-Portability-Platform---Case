package br.com.payroll.portability.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.payroll.portability.integration.central.CentralException;
import br.com.payroll.portability.portability.application.IdempotencyConflictException;
import br.com.payroll.portability.shared.domain.DomainException;
import br.com.payroll.portability.shared.domain.ForbiddenException;
import br.com.payroll.portability.shared.domain.InstallmentConflictException;
import br.com.payroll.portability.shared.domain.NotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.server.ResponseStatusException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsDomainAndIdempotencyConflicts() {
        ProblemDetail domain = handler.domain(new DomainException("bad"));
        assertEquals(HttpStatus.BAD_REQUEST.value(), domain.getStatus());
        assertEquals("bad", domain.getProperties().get("error"));

        ProblemDetail idem = handler.idempotency(new IdempotencyConflictException("collision"));
        assertEquals(HttpStatus.CONFLICT.value(), idem.getStatus());
    }

    @Test
    void mapsNotFoundAndForbidden() {
        assertEquals(
                HttpStatus.NOT_FOUND.value(),
                handler.notFound(new NotFoundException("missing")).getStatus());
        assertEquals(
                HttpStatus.FORBIDDEN.value(),
                handler.forbidden(new ForbiddenException("denied")).getStatus());
    }

    @Test
    void mapsInstallmentConflict() {
        ProblemDetail detail =
                handler.installmentConflict(
                        InstallmentConflictException.alreadyReserved("parcela-1"));
        assertEquals(HttpStatus.CONFLICT.value(), detail.getStatus());
        assertEquals("parcela-1", detail.getProperties().get("parcelaId"));
    }

    @Test
    void mapsCentralStatuses() {
        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                handler.central(new CentralException("t", true, 503)).getStatus());
        assertEquals(
                HttpStatus.FORBIDDEN.value(),
                handler.central(new CentralException("f", false, 403)).getStatus());
        assertEquals(
                HttpStatus.CONFLICT.value(),
                handler.central(new CentralException("c", false, 409)).getStatus());
        assertEquals(
                HttpStatus.BAD_GATEWAY.value(),
                handler.central(new CentralException("p", false, 400)).getStatus());
    }

    @Test
    void mapsDataIntegrityReservationAndGeneric() {
        ProblemDetail reserved =
                handler.dataIntegrity(
                        new DataIntegrityViolationException(
                                "x", new RuntimeException("uq_active_installment_reservation")));
        assertEquals(HttpStatus.CONFLICT.value(), reserved.getStatus());
        assertEquals("Parcela já reservada", reserved.getDetail());

        ProblemDetail generic = handler.dataIntegrity(new DataIntegrityViolationException("other"));
        assertEquals(HttpStatus.CONFLICT.value(), generic.getStatus());
    }

    @Test
    void mapsValidationAndMissingHeader() {
        MethodArgumentNotValidException manv = mock(MethodArgumentNotValidException.class);
        BindingResult binding = mock(BindingResult.class);
        when(manv.getBindingResult()).thenReturn(binding);
        when(binding.getFieldErrors())
                .thenReturn(List.of(new FieldError("req", "parcelaId", "must not be blank")));

        ProblemDetail validation = handler.beanValidation(manv);
        assertEquals(HttpStatus.BAD_REQUEST.value(), validation.getStatus());

        MissingRequestHeaderException missing = mock(MissingRequestHeaderException.class);
        when(missing.getHeaderName()).thenReturn("Idempotency-Key");
        ProblemDetail header = handler.missingHeader(missing);
        assertEquals(HttpStatus.BAD_REQUEST.value(), header.getStatus());
    }

    @Test
    void mapsResponseStatusException() {
        ResponseEntity<ProblemDetail> response =
                handler.responseStatus(
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "missing"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("missing", response.getBody().getDetail());
    }
}
