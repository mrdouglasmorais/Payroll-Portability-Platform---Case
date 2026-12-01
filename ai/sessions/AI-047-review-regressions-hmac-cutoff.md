# AI-047 — Correção das regressões do PR #15 (HMAC + corte)

- Task / spec / ADR: revisão humana do PR #15; SPEC-006/008; ADR-007/009; RF06
- Tool and model: Cursor cloud agent (Composer)
- Skills loaded: financial-domain, state-machine, message-integrity, ai-governance, test-engineering, documentation
- Actual prompt (redacted): revisão completa do PR #15 (itens 1–15) pedindo correção dos críticos 4 e 12 (HMAC→REJEITADA; corte após CONFIRMADA), médios (UNAVAILABLE sem restore / agenda vazia; SHAs das sessões; V10; Co-authored-by), com atenção a cada detalhe
- Constraints: não mergear até corrigir; não reescrever histórico de formatação; SHAs originais das sessões; testes para HMAC 401 e corte pós-aceite

## Changes / files

- Central `HmacFilter`: HMAC/auth → **401** (não 403)
- Plataforma: `isBusinessRejection` só 403/409; worker aplica só em SUBMIT; `401` → `HMAC_FAILURE` / `REQUIRES_REVIEW`
- Corte: checagem antes da SUBMIT; em `confirmWithFence` Central é SoT (alerta se corte já passou)
- Agenda: restore UNAVAILABLE→OPEN; agenda autorizada vazia não zera OPEN locais
- Sessões AI-000…007/011/031/032: Commit reference = SHA original de criação
- V10 comentário; `ai/README` honestidade do trailer Co-authored-by; ADR-007/009 + SPEC-006/008

## Suggestions rejected and why

- Reescrever commits antigos só para separar formatação — rejeitado (histórico já publicado no PR)
- Distinguir HMAC só por corpo mantendo 403 — preferiu-se 401 na Central (mais claro e alinhado a ADR-007)

## Commands and actual outputs

```text
$ cd apps/central-simulator && ./mvnw -B verify
BUILD SUCCESS — CentralHmacIT espera 401 para assinatura/replay/skew

$ cd apps/portability-api && ./mvnw -B verify
BUILD SUCCESS — Jacoco OK; ITs: HMAC 401 → REQUIRES_REVIEW; cutoff pré-SUBMIT;
  cutoff pós-CONFIRMADA → CONFIRMADA + alerta; UNAVAILABLE restore; agenda vazia
```

## Validation

- Validation: PASS (Maven verify ambos apps)
- Human review / decision: closed — mergeado no PR [#15](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/15) (`fd6ce42` na `main`)
- Commit reference: `8513d8dbcfd9da0fbfc35973cb370dc684d2bf1b`
- Remaining risks: formatação ainda misturada nos commits anteriores do PR (sem rewrite); E2E Compose NOT_RUN neste turno
