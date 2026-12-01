package br.com.payroll.portability.consent.adapter.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RevokeAuthorizationRequest(
        @NotBlank @Size(max = 128) String beneficiarioId,
        @NotBlank @Size(max = 128) String convenioId) {}
