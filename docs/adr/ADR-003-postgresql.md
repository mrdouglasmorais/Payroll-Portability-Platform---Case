# ADR-003: postgresql

Status: Accepted

## Context
Technical challenge requires a maintainable, auditable simulated financial workflow.

## Decision
Separate logical databases for API and Central. Access via **Spring JDBC** (explicit SQL, `NUMERIC`/`timestamptz`) — not JPA/Hibernate — so financial invariants stay visible in repositories and migrations.

## Alternative
In-memory or shared database; JPA/ORM for persistence.

## Consequences
Durability and realistic isolation; local DB setup.

## Revisit
Reassess if measured constraints or business requirements invalidate this decision.
