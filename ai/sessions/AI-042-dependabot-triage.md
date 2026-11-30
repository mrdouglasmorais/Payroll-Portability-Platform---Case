# AI-042 — Triagem das PRs do Dependabot

**Date:** 2026-11-30  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** devsecops  

## Prompt (redacted)

Analise as PRs e aplique se fizer sentido.

## Decision

Merge na main das PRs com CI verde e bump compatível com o runtime: #5 (`@axe-core/playwright` 4.14.1), #6 (Vite 8.4.0), #9 e #10 (Spotless 3.12.0, `spotless:check` passou), #3 (`setup-node` v7, Node continua 24).

`actions/checkout` v7 e `actions/setup-java` v6 entram no workflow atual. As PRs #2 e #4 conflitavam e o branch delas não tinha o passo que instala o Maven antes do CodeQL.

Fora: #7 sobe PITest 1.20.0 → 1.30.2 e o job de mutação estava skipped. #8 leva `@types/node` para 26 com CI em Node 24.

## Changes / files

- `.github/workflows/ci.yml`
- `ai/sessions/AI-042-dependabot-triage.md`

## Validation

Merges via `gh pr merge --merge`. O push deste commit ainda roda o pre-push `clean verify`.

## Remaining risks

- Spotless 3.x pode formatar diferente no próximo arquivo Java editado; o check do CI já passou no tree atual
- PITest e `@types/node` continuam nas PRs abertas
