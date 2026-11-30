# AI-039 — Nomes legíveis na jornada de sequência

**Date:** 2026-11-30  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** documentation, ai-governance  

## Prompt (redacted)

Ajustar a notação J→C, C→J (e as demais letras da jornada) para ficar mais intuitiva.

## Decision

Substituir as letras do diagrama (W, A, D, J, C) pelos participantes: Console, API, Postgres, Worker, Central. A seta continua significando quem chama quem. Sem mudança de comportamento.

## Changes / files

- `docs/architecture/overview.md` — flowchart e sequenceDiagram
- `ide/intellij/README.md` — coluna Passo
- `ide/intellij/portability-api-sequence.breakpoints.xml` — descrições
- Comentários `SEQ_*` em AuthorizationController, AgendaController, PortabilityController, CreatePortabilityService, CentralPortabilityWorker
- `ai/sessions/AI-039-sequence-step-names.md`

## Validation

```text
cd apps/portability-api && ./mvnw -B -q spotless:check  # exit 0
```

Linhas dos `SEQ_*` inalteradas (breakpoints 0-based continuam válidos). Testes de comportamento: NOT_RUN (só texto).

## Remaining risks

- Cópia local em `.idea/workspace.xml` não atualiza sozinha; quem já mergeou o XML precisa repetir o merge para ver as descrições novas no IntelliJ
- Commit: neste conjunto, junto com a jornada renomeada
