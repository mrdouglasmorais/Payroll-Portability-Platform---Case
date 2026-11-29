# IntelliJ — run configurations e breakpoints (lab)

`.idea/` is gitignored.

## Debug run configurations

1. Create `.idea/runConfigurations/` in the repo root (IntelliJ does this after first open).
2. Copy the XML files from `runConfigurations/` into `.idea/runConfigurations/`.
3. Reload the project (or reopen the Run/Debug Configurations dialog).

See [docs/runbooks/load-test-intellij-debug.md](../../docs/runbooks/load-test-intellij-debug.md).

## Sequence journey (`portability-api`)

Markers `// SEQ_*` follow [overview.md](../../docs/architecture/overview.md) (Miro 22) plus opt-in/agenda from the lifecycle.

| Tag | Arrow | Where |
| --- | --- | --- |
| `SEQ_01_OPTIN` | Opt-in | `AuthorizationController` |
| `SEQ_02_AGENDA` | Agenda | `AgendaController` |
| `SEQ_03_POST_IDEMPOTENCY` | W→A POST + Idempotency-Key | `PortabilityController` |
| `SEQ_04_ATOMIC_COMMIT` | A→D operação+reserva+evento+job | `CreatePortabilityService` |
| `SEQ_05_HTTP_202` | A→W 202 + operationId | `PortabilityController` |
| `SEQ_06_SIGNED_SUBMIT` | J→C POST assinado (fora da TX) | `CentralPortabilityWorker.submit` |
| `SEQ_07_ATTACH_PROTOCOL` | C→J 202 + protocolo | `CentralPortabilityWorker.submit` |
| `SEQ_08_POLL_STATUS` | J→C GET status | `CentralPortabilityWorker.poll` |
| `SEQ_09_CENTRAL_OUTCOME` | C→J PENDENTE ou terminal | `CentralPortabilityWorker.poll` |
| `SEQ_10_CONFIRM_AUDIT` | J→D confirma + auditoria | `CentralPortabilityWorker.poll` |
| `SEQ_11_REJECT_AUDIT` | J→D rejeita + auditoria | `CentralPortabilityWorker.poll` |

Native IntelliJ line-breakpoints (suspend **Thread**): merge `portability-api-sequence.breakpoints.xml` into `.idea/workspace.xml` (`XDebuggerManager`) after opening the project, then **View → Breakpoints**. Start **portability-api [Debug]**. IntelliJ lands on the `SEQ_*` comment and skips to the next executable line.

Find in Files → `SEQ_` works without XML. `SQS_*` is the outbox/SQS interview overlay, not this as-is journey.
