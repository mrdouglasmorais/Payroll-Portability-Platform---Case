# SPEC-002-schedule

Status: Accepted

Source mapping: RF2. Identifiers assigned locally, not in original challenge.

## Behavior
Fetch Central agenda scoped to authorized agreements; show amount, date, agreement and status; no real data. Persist local snapshots; mark OPEN parcels missing from the Central response as `UNAVAILABLE` (never touch `RESERVED`/`PORTED`). API agenda status prefers **local** status (e.g. `RESERVED`) over Central `OPEN`.

## Acceptance
Unauthorized agreement excluded; open future installments shown; failures visible. Parcel that disappears from Central → `UNAVAILABLE` and not selectable; `RESERVED` untouched.

## Evidence
`SyncAgendaServiceTest`, `InstallmentUnavailableSyncIT`, dual-stack, Playwright.
