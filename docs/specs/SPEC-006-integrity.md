# SPEC-006-integrity

Status: Accepted

Source mapping: RNF1. Identifiers assigned locally, not in original challenge.

## Behavior
Sign request and response using HMAC-SHA256; canonical UTF-8 format documented before coding; cover raw body hash, method, path/query, timestamp, nonce, key ID, correlation and idempotency key; responses bind request nonce and status.

## Acceptance
Reject altered body, invalid signature, expired timestamp and replay with HTTP **401**; fresh retry nonce preserves key. Business denials stay 403/409 so HMAC never maps to `REJEITADA`.

## Evidence
Central simulator (M3): `HmacCanonicalTest`, `CentralHmacIT` (invalid signature, replay). Canonical format: `docs/architecture/hmac-canonical.md`.
