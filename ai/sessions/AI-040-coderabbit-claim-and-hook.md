# AI-040 — Falha pós-claim no worker e stage seletivo no pre-commit

**Date:** 2026-11-30  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** java-engineering, test-engineering, ai-governance  

## Prompt (redacted)

Implementar a triagem do CodeRabbit: mover a leitura de correlação para o handler que reagenda ou esgota o job, e no pre-commit re-adicionar só os paths que já estavam no stage.

## Decision

O `findById` de correlação fica dentro do `try` que chama `failTransient`. O fence do claim não muda; a tentativa sobe, ou o job esgota no limite. O hook deixa de usar `git add -u` no módulo.

## Changes / files

- `apps/portability-api/.../CentralPortabilityWorker.java`
- `apps/portability-api/.../CentralPortabilityWorkerTest.java`
- `.githooks/pre-commit`
- `ai/sessions/AI-040-coderabbit-claim-and-hook.md`

## Validation

```text
cd apps/portability-api && ./mvnw -B -Dtest=CentralPortabilityWorkerTest test
# Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
bash -n .githooks/pre-commit   # ok
bash .githooks/pre-commit      # exit 0 (índice vazio, Spotless não rodou)
```

`CentralPortabilityWorkerIT`: NOT_RUN (exige Docker). Primeira execução do teste no sandbox falhou no self-attach do Mockito; a repetição fora do sandbox passou.

## Remaining risks

- Spotless ainda formata o módulo inteiro no disco; só não entra no commit o que não estava staged
- Commit: neste conjunto, junto com o teste e o pre-commit
