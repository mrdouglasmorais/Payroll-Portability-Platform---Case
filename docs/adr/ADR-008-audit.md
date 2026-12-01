# ADR-008: audit

Status: Accepted

## Context
Technical challenge requires a maintainable, auditable simulated financial workflow. Audit must not be mutable after the fact.

## Decision
Append-only ordered events in `operation_events` (sequence + correlation ID; secrets/account details redacted). Database enforces immutability: triggers reject `UPDATE` and `DELETE` (`V10__operation_events_append_only.sql`). Application only inserts.

## Alternative
Overwrite history; rely only on application discipline without DB triggers.

## Consequences
Traceability; retention and storage costs; lab/tests that need cleanup must truncate via Flyway-fresh volumes or delete through drop/recreate — not row UPDATE/DELETE (integration test asserts rejection).

## Revisit
Reassess if measured constraints or business requirements invalidate this decision.
