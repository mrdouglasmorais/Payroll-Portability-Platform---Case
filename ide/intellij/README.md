# IntelliJ — run configurations e breakpoints (lab)

`.idea/` is gitignored.

## Debug run configurations

1. Create `.idea/runConfigurations/` in the repo root (IntelliJ does this after first open).
2. Copy the XML files from `runConfigurations/` into `.idea/runConfigurations/`.
3. Reload the project (or reopen the Run/Debug Configurations dialog).

See [docs/runbooks/load-test-intellij-debug.md](../../docs/runbooks/load-test-intellij-debug.md).

## Sequence journey (`portability-api`)

Markers `// SEQ_*` follow [overview.md](../../docs/architecture/overview.md) (Miro 22) plus opt-in/agenda from the lifecycle.

| Tag | Passo | Where |
| --- | --- | --- |
| `SEQ_01_OPTIN` | Operador autoriza na API | `AuthorizationController` |
| `SEQ_02_AGENDA` | Operador consulta a agenda na API | `AgendaController` |
| `SEQ_03_POST_IDEMPOTENCY` | Console → API: POST + Idempotency-Key | `PortabilityController` |
| `SEQ_04_ATOMIC_COMMIT` | API → Postgres: operação + reserva + evento + job | `CreatePortabilityService` |
| `SEQ_05_HTTP_202` | API → Console: 202 + operationId | `PortabilityController` |
| `SEQ_06_SIGNED_SUBMIT` | Worker → Central: POST assinado (fora da TX) | `CentralPortabilityWorker.submit` |
| `SEQ_07_ATTACH_PROTOCOL` | Central → Worker: 202 + protocolo | `CentralPortabilityWorker.submit` |
| `SEQ_08_POLL_STATUS` | Worker → Central: GET status | `CentralPortabilityWorker.poll` |
| `SEQ_09_CENTRAL_OUTCOME` | Central → Worker: PENDENTE ou terminal | `CentralPortabilityWorker.poll` |
| `SEQ_10_CONFIRM_AUDIT` | Worker → Postgres: confirma + auditoria | `CentralPortabilityWorker.poll` |
| `SEQ_11_REJECT_AUDIT` | Worker → Postgres: rejeita + auditoria | `CentralPortabilityWorker.poll` |

Native IntelliJ line-breakpoints (suspend **Thread**): merge `portability-api-sequence.breakpoints.xml` into `.idea/workspace.xml` (`XDebuggerManager`) after opening the project, then **View → Breakpoints**. Start **portability-api [Debug]**. IntelliJ lands on the `SEQ_*` comment and skips to the next executable line.

Find in Files → `SEQ_` works without XML. `SQS_*` is the outbox/SQS interview overlay, not this as-is journey.
