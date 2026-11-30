# AI-029 — Atalhos Maven para lab (seed / sync / wipe)

**Date:** 2026-11-28  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** java-engineering, devsecops, documentation, ai-governance  

## Prompt (redacted)

Atalhos de comando para popular dados, limpar e demais — preferência Maven.

## Constraints

- Sem clean-seed que reabra `PORTED` / DELETE financeiro.
- POM raiz não agrega builds dos apps Spring Boot.
- Encapsular scripts existentes em `scripts/lab-*.sh`.

## Changes / files

- `pom.xml` (profiles `lab-help`, `lab-seed-interview`, `lab-seed-ui`, `lab-sync-auth`, `lab-reset`, `lab-wipe`)
- `mvnw` (delegates to `apps/portability-api/mvnw -f pom.xml`)
- `README.md`, `docs/architecture/seed-inventory.md`

## Validation

```text
$ ./mvnw -q -Plab-help          # help OK
$ ./mvnw -q -Plab-reset         # LAB_RESET_REFUSED + tip; exit 0
$ ./mvnw -q -Plab-seed-interview -Dlab.suffix=mvnlab
  LAB_INTERVIEW_SEED_OK suffix=mvnlab
$ ./mvnw -q -Plab-sync-auth     # 15 authorizations listed
```

`lab-wipe` **NOT_RUN** (destrutivo; Compose lab em uso).

## Remaining risks

- Host sem Docker → seeds falham (esperado).
- `lab-help` é `activeByDefault`; outro `-P` o desativa (comportamento Maven).
