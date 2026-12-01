# AI-048 — Corte só na 1ª SUBMIT (resíduo pós-review)

- Task / spec / ADR: resíduo 1 da revisão humana do PR #15; ADR-007; SPEC-008
- Tool and model: Cursor cloud agent (Composer)
- Skills loaded: financial-domain, state-machine, test-engineering, ai-governance
- Actual prompt (redacted): resíduos — (1) corte no reenvio após aceite perdido diverge das bases; aplicar corte só na 1ª tentativa; (2) comentário V10 impreciso (plataforma só V1–V4); (3) formatação misturada (não bloqueia merge)
- Constraints: mesma branch do PR #15; sem rewrite de histórico de formatação

## Changes / files

- `CentralPortabilityWorker.submit`: cutoff só se `attemptCount == 0`
- IT `cutoffAfterLostAcceptanceStillResubmitsAndConfirms`
- V10 comentário: próximo livre após V1–V4
- ADR-007 / SPEC-008 / README trade-off alinhados

## Suggestions rejected and why

- Separar formatação em commit/histórico próprio — rejeitado de novo (não reescrever PR publicado); item 3 permanece limitação de revisão

## Commands and actual outputs

```text
$ cd apps/portability-api && ./mvnw -B verify
BUILD SUCCESS — IT cutoffAfterLostAcceptanceStillResubmitsAndConfirms verde;
  1ª SUBMIT ainda rejeita por corte; reenvio após aceite perdido confirma
```

## Validation

- Validation: PASS (portability-api verify)
- Human review / decision: closed — mergeado no PR [#15](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/15) (`fd6ce42` na `main`)
- Commit reference: `22321e8581b5dc83a9f97c36e3368b66fa319c28`
