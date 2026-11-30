# ADR-004: central-simulator

Status: Accepted

## Context
Technical challenge requires a maintainable, auditable simulated financial workflow.

## Decision
Independent HTTP service. **Deterministic** faults via beneficiary suffix / `X-Sim-Fault` for CI; optional **probabilistic** faults via `CENTRAL_FAULT_RATE` + seed for demos (default rate `0`).

## Alternative
Inline mock only; probabilistic-only chaos without reproducible CI paths.

## Consequences
Tests real failure windows; extra process.

## Lab note (Flyway V12 comment)
Interview persona seeds use Star Wars aliases. A comment in `V12__interview_persona_seeds.sql` was edited to remove leftover real-name tokens. **Do not rewrite git history.** Labs whose Postgres volume already applied the previous V12 checksum should run Flyway `repair` (or `./mvnw -Plab-wipe` + compose) after pull — documented also in README limitações.

## Revisit
Reassess if measured constraints or business requirements invalidate this decision.
