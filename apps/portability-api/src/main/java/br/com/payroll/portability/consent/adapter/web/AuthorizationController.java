package br.com.payroll.portability.consent.adapter.web;

import br.com.payroll.portability.consent.adapter.web.dto.AuthorizationRequest;
import br.com.payroll.portability.consent.adapter.web.dto.AuthorizationResponse;
import br.com.payroll.portability.consent.adapter.web.dto.RevokeAuthorizationRequest;
import br.com.payroll.portability.consent.application.RequestAuthorizationService;
import br.com.payroll.portability.consent.application.RevokeConsentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
public class AuthorizationController {

    private final RequestAuthorizationService service;
    private final RevokeConsentService revokeConsentService;

    public AuthorizationController(
            RequestAuthorizationService service, RevokeConsentService revokeConsentService) {
        this.service = service;
        this.revokeConsentService = revokeConsentService;
    }

    @PostMapping("/api/v1/autorizacoes")
    public ResponseEntity<AuthorizationResponse> create(
            @Valid @RequestBody AuthorizationRequest body,
            @RequestHeader(value = "X-Correlation-Id", required = false) @Size(max = 128)
                    String correlationId) {
        String authId =
                service.authorize(
                        body.beneficiarioId(),
                        body.convenioId(),
                        correlationId == null || correlationId.isBlank()
                                ? UUID.randomUUID().toString()
                                : correlationId);
        // SEQ_01_OPTIN — Operador autoriza na API (HMAC à Central; a UI só fala com a API).
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthorizationResponse(authId));
    }

    @PostMapping("/api/v1/autorizacoes/revogar")
    public ResponseEntity<Void> revoke(@Valid @RequestBody RevokeAuthorizationRequest body) {
        revokeConsentService.revoke(body.beneficiarioId(), body.convenioId());
        return ResponseEntity.noContent().build();
    }
}
