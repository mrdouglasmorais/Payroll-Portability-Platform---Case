# AI-034 — Star Wars aliases for interview personas

**Date:** 2026-11-29  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** privacy-engineering, documentation  

## Prompt (redacted)

Substituir IDs/rótulos de personas (Postman, V12, twins de falha) por aliases Star Wars — não expor nomes reais de pessoas.

## Decision

| Persona (lab) | `beneficiary_id` | Parcelas |
| --- | --- | --- |
| Luke Skywalker | `ben-luke` | `parcela-luke-1..3` |
| Han Solo | `ben-han` | `parcela-han-1..2` |
| Leia Organa | `ben-leia` | `parcela-leia-1..2` |
| Rey | `ben-rey` | `parcela-rey-1..2` |
| Rejeição | `ben-luke-reject` | `parcela-luke-reject-1` |
| 503 | `ben-leia-503` | `parcela-leia-503-1` |
| Timeout | `ben-han-timeout` | `parcela-han-timeout-1` |

E-mails: rótulos fictícios `*@*.lab` apenas.

## Changes / files

- `apps/central-simulator/.../V12__interview_persona_seeds.sql`
- `scripts/lab-seed-interview-personas.sh`
- `postman/**` (personas + falhas + environment + READMEs)
- `docs/architecture/seed-inventory.md`, `README.md`
- `ai/sessions/AI-034-star-wars-interview-personas.md`

## Validation

NOT_RUN no momento da redação; wipe + migrate: `./mvnw -Plab-wipe && docker compose up --build -d`.

## Remaining risks

- Volume Postgres com seeds anteriores: exige wipe (checksum Flyway V12)
- Sessões AI históricas anteriores a esta podem ainda conter rótulos antigos (evidência imutável)
