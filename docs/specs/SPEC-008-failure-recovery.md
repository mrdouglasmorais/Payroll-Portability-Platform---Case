# SPEC-008-failure-recovery

Status: Accepted

Source mapping: RF6/RNF3/RNF4. Identifiers assigned locally, not in original challenge.

## Behavior
Bound retries with persisted next_run_at, backoff and jitter; honor Retry-After; lease and fence worker; exhausted or contradictory response requires review without business rejection — **except** synchronous Central business denials (`403` unauthorized agreement / `409` installment not open on SUBMIT), which become `REJEITADA` and release the reservation. HMAC/auth failures are HTTP `401` and stay technical (`REQUIRES_REVIEW`).

## Acceptance
Timeout, 503, unexpected response, invalid signature (`401`) and worker crash are distinguishable; reservations stay held for ambiguous outcome. Central `409`/`403` on submit → `REJEITADA` + reservation released. Central `401` (HMAC) / `400` → `REQUIRES_REVIEW` (exhausted). Central `503` → stays `PENDENTE` with retry. Discount cutoff is checked on the **first SUBMIT attempt** only; retries always re-send with the same idempotency key. After Central `CONFIRMADA`, confirm locally (alert only if cutoff slipped).

## Evidence
M4: transient Central failure leaves `PENDENTE` and holds reservation (`CentralPortabilityWorkerIT.transientFailureDoesNotRejectBusiness`).  
Business 409/403 on SUBMIT → `REJEITADA` (`CentralPortabilityWorkerIT` conflict/forbidden paths). HMAC 401 → `REQUIRES_REVIEW` (not rejection). Cutoff na 1ª SUBMIT; reenvio após aceite perdido + corte vencido ainda confirma.  
M7: lost acceptance response recovers same protocol on retry; restart resumes POLL without resubmit; Compose `tests/e2e/timeout-recovery.sh`.
