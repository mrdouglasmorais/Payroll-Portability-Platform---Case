# ADR-007: state-machine

Status: Accepted

## Context
Operators must never confuse integration failure with business rejection (RF06). Synchronous Central client errors are not all the same.

## Decision
Separate **business** status (`PENDENTE` / `CONFIRMADA` / `REJEITADA`) from **technical** job status (`PENDING` / `RUNNING` / `FAILED` / `SUCCEEDED` / `EXHAUSTED`).

- **Business rejection (sync):** Central `403` (unauthorized agreement) / `409` (installment not open) on **SUBMIT only** → `rejectWithFence` → `REJEITADA` and reservation released.
- **Technical / review:** `400`, HMAC/auth `401` (Central `HmacFilter`), exhausted retries → job `EXHAUSTED`; API projects `processing.status = REQUIRES_REVIEW`; business stays `PENDENTE` until a verified terminal outcome (or explicit reject path above). HMAC failure must never become `REJEITADA`.
- **Cutoff:** enforced at create and again on the **first SUBMIT attempt only**. Retries (e.g. lost acceptance) always re-send with the same idempotency key so Central can return the existing protocol. After Central `CONFIRMADA`, Central is source of truth — confirm locally and alert if cutoff would have failed; never reject and diverge.
- **Transient:** `503` / timeout / `429` → retry; business stays `PENDENTE`.

API projection: when the job is `EXHAUSTED`, `GET` status returns `processing.status = REQUIRES_REVIEW` while business status stays `PENDENTE` until a verified Central terminal outcome. See [contract-divergences.md](../architecture/contract-divergences.md).

## Alternative
Single status enum mixing business and transport failures; map all permanent 4xx to `EXHAUSTED` (previous behaviour left reservations stuck).

## Consequences
Avoid false rejection for ambiguous transport failures; free reservations on clear business 403/409; reconciliation still needed for `REQUIRES_REVIEW` ([runbook](../runbooks/reconciliation.md)).

## Revisit
Reassess if product requires an explicit persisted `REQUIRES_REVIEW` column (today it is derived).
