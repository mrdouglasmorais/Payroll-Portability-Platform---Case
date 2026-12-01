# AI-046 — Pendências review (backlog P0–P2)

- Task / spec / ADR: backlog do owner (itens 1–15); SPEC-001/002/008; ADR-003/004/007/008/009
- Tool and model: Cursor cloud agent (Composer)
- Skills loaded: ai-governance, spec-driven-development, financial-domain, audit-engineering, idempotency-engineering, message-integrity, state-machine, java-engineering, spring-boot-engineering, test-engineering, privacy-engineering
- Actual prompt (redacted): texto integral do backlog “Pendências — Payroll-Portability-Platform---Case” (itens 1–15 + validação final), enviado nesta sessão; não inventar prompts de sessões antigas
- Constraints: branch `fix/pendencias-review` a partir de main; PR para main; migrations novas (V10+ plataforma; V12 Central só comentário + repair documentado); negócio com teste; não reescrever histórico git; não inventar prompts

## Changes / files

- README: seção **Trade-offs considerados**; HMAC/assignee sem Docker; limitações consent/Flyway
- AI sessions: Actual prompt onde faltava; Human review fechado; tabela de resultados em `ai/README.md`
- `V10__operation_events_append_only.sql` + `OperationEventsAppendOnlyIT`; ADR-008
- Worker: 403/409 → `rejectWithFence`; 400 → EXHAUSTED; 503 retry; ADR-007 / SPEC-008
- Agenda: `UNAVAILABLE` + status local; `V11`; SyncAgenda + IT
- Credor de `app.portability.assignee-creditor`; OpenAPI/UI/Postman
- HMAC sem default; actuator default health/info; conta bancária; valor zero; corte D-x; Hashing + `MessageDigest.isEqual`; consent REVOKED documentado
- Nomes reais removidos (AI-025 + comentário V12); decisão Flyway repair

## Suggestions rejected and why

- Reescrever V12 no git history — rejeitado (checksum/lab); só comentário + documentar `flyway repair`
- Inventar prompts das sessões AI-000…007 — rejeitado; nota honesta “prompt original não preservado”
- Numeração `V5__operation_events…` — rejeitado: V5–V9 já existem; usou V10

## Commands and actual outputs

```text
$ cd apps/portability-api && ./mvnw -B verify
BUILD SUCCESS — Jacoco checks met; Failsafe ITs verdes (incl. append-only, 409/403/400, unavailable)

$ cd apps/central-simulator && ./mvnw -B verify
BUILD SUCCESS — Jacoco checks met

$ cd apps/web && pnpm test && pnpm build
Test Files  7 passed (7) / Tests  15 passed (15)
✓ built
```

E2E Compose/Playwright: ver sessão/PR se executados neste ambiente; caso contrário NOT_RUN no relatório.

## Validation

- Validation: PASS (Maven verify ambos apps + web test/build); E2E Compose pode ser NOT_RUN se não rodado
- Human review / decision: closed — mergeado no PR [#15](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/15) (`fd6ce42` na `main`)
- Commit reference: `d6044bb17e71f78ec9b4164dff5114b5ffeafd26`
- Remaining risks: lab volumes com V12 antiga precisam `flyway repair` após pull; canal/evidência de consentimento ainda limitação
