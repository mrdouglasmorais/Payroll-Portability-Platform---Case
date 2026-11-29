# AI-036 — IntelliJ breakpoints for portability-api sequence journey

**Date:** 2026-11-29  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** java-engineering, documentation  

## Prompt (redacted)

Incluir breakpoints pelas jornadas da `portability-api` conforme o diagrama de sequência; deve funcionar no IntelliJ. Não implantar k8s.

## Decision

Marcadores `// SEQ_01`…`SEQ_11` no código (Find in Files) alinhados a `docs/architecture/overview.md` + opt-in/agenda. Template IntelliJ (`suspend=THREAD`): `ide/intellij/portability-api-sequence.breakpoints.xml` (merge em `.idea/workspace.xml`). Sem script de instalação no tree.

`SQS_*` permanece o overlay de entrevista (outbox); `SEQ_*` é a jornada as-is.

## Changes / files

- Comments `SEQ_*` em Authorization/Agenda/Portability controllers, CreatePortabilityService, CentralPortabilityWorker
- `ide/intellij/portability-api-sequence.breakpoints.xml`, `ide/intellij/README.md`
- `docs/architecture/overview.md`, `docs/runbooks/load-test-intellij-debug.md`, `README.md`

## Validation

```text
rg '// SEQ_' apps/portability-api/src/main/java  # 11 tags
cd apps/portability-api && ./mvnw -q spotless:apply  # PASS
```

Hit-test no Debug: NOT_RUN neste ambiente (requer IntelliJ Debug + request).

## Remaining risks

- XML de breakpoints usa linhas 0-based; regenerar se os `SEQ_*` mudarem de linha
- Worker `tick` a 1s: manter Suspend=Thread
- `.idea/` gitignored — merge local do XML após clone
