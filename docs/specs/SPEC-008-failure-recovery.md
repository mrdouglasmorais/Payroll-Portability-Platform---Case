# SPEC-008-failure-recovery

Status: Accepted

Source mapping: RF6/RNF3/RNF4. Identifiers assigned locally, not in original challenge.

## Behavior
Bound retries with persisted next_run_at, backoff and jitter; honor Retry-After; lease and fence worker; exhausted or contradictory response requires review without business rejection — **except** synchronous Central business denials (`403` / `409` on SUBMIT), which become `REJEITADA` and release the reservation.

## Acceptance
Timeout, 503, unexpected response, invalid signature and worker crash are distinguishable; reservations stay held for ambiguous outcome. Central `409`/`403` on submit → `REJEITADA` + reservation released. Central `400` → `REQUIRES_REVIEW` (exhausted). Central `503` → stays `PENDENTE` with retry.

## Evidence
M4: transient Central failure leaves `PENDENTE` and holds reservation (`CentralPortabilityWorkerIT.transientFailureDoesNotRejectBusiness`).  
Business 409/403 → `REJEITADA` (`CentralPortabilityWorkerIT` conflict/forbidden paths).  
M7: lost acceptance response recovers same protocol on retry; restart resumes POLL without resubmit; Compose `tests/e2e/timeout-recovery.sh`.
