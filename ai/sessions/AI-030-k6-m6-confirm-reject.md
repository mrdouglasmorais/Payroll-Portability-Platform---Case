# AI-030 — M6 k6 confirm + reject na mesma execução

**Date:** 2026-11-28  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** performance-engineering, message-integrity, documentation, ai-governance  

## Prompt (redacted)

Incluir rejeitados nos testes de carga; mesma execução com chaves distintas explorando todos os cenários.

## Decision

- Rejeição = sufixo `ben-001-reject` (FaultSelector), não segundo HMAC secret.
- Chaves distintas = `Idempotency-Key` + `X-Correlation-Id` únicos por operação.
- HMAC API↔Central permanece o secret compartilhado do lab.

## Changes / files

- `scripts/lab-seed-load-reject-parcels.sh` + profile `lab-seed-load-reject`
- `tests/performance/k6-m6-portability.js` (VU even/odd, poll, counters)
- `tests/performance/README.md`, `docs/architecture/seed-inventory.md`, `README.md`, `pom.xml`

## Validation

```text
$ ./mvnw -q -Plab-seed-load-reject -Dlab.count=20
  LAB_REJECT_LOAD_SEED_OK count=20

$ docker run … k6 … -e K6_VUS=2 -e K6_DURATION=15s - < k6-m6-portability.js
  checks 100%
  errors 0%
  rejected_terminal: 7
```

## Remaining risks

- Onda única de parcelas: após esgotar OPEN, create vira 400/409 (esperado).
- Poll curto pode deixar `pending_after_poll` sob worker lento.
