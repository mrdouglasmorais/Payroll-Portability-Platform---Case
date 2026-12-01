# AI-050 — Higiene hexagonal, worker e revoke

- Task / spec / ADR: boas práticas pós-#15/#16; SPEC-001; ADR-007; ArchUnit
- Tool and model: Cursor cloud agent (Composer)
- Skills loaded: java-engineering, spring-boot-engineering, api-contract-design, documentation, ai-governance, test-engineering
- Actual prompt (redacted): fechar o que ainda segura a nota — SyncAgendaService sem HTTP; worker &lt; concentrado; revoke HTTP; AI-049 pending; tip README vs main `128b003`
- Constraints: branch `cursor/hygiene-hex-worker-revoke-f950` a partir de main; PR para main

## Changes / files

- `NotFoundException` / `ForbiddenException` + handler; `SyncAgendaService` sem `ResponseStatusException`
- ArchUnit: `application` não depende de `org.springframework.web`
- Worker: `SubmitToCentralHandler`, `PollCentralHandler`, `ProcessingJobSupport`
- `POST /api/v1/autorizacoes/revogar` + OpenAPI + SPEC-001 + README
- Tip evidence (na época do #17) → `128b003`; AI-049 closed; tip pós-merge em AI-051
- Breakpoints SEQ_06…11 apontam aos handlers; `SQS_08_DELAY_SECONDS` em `ProcessingJobSupport.reschedulePoll`

## Suggestions rejected and why

- Revogar também na Central — rejeitado: simulador sem API de revoke; documentado como limitação

## Commands and actual outputs

```text
$ (cd apps/portability-api && ./mvnw -B verify)
BUILD SUCCESS — ArchUnit application≠web; SyncAgenda sem ResponseStatusException;
  worker orchestration ~214 linhas; revoke 204 IT

$ npx @redocly/cli lint contracts/openapi/platform.yaml
validated (warnings pré-existentes de components unused)
```

## Validation

- Validation: PASS
- Human review / decision: closed — mergeado no PR [#17](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/17) (`dc7fed0` na `main`)
- Commit reference: `b014402` (tip do #17; merge `dc7fed0`)
- Remaining risks: crash entre aceite Central e persistência local do protocolo não coberto pela validação deste PR — mitigação em ADR-005 / runbook de reconciliação; revoke lab sem ownership/fencing de fila (autorização remota pode permanecer; trabalho já enfileirado ou admitido concorrentemente pode seguir); re-opt-in no Compose pode falhar se a Central reusar o mesmo `authorizationId` ainda único na linha REVOKED; revoke por beneficiário+convênio não é retry-safe se um re-grant ocorrer antes do retry
