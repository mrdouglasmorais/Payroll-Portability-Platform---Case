# Fila SQS + outbox — roteiro de entrevista

## Busca no IntelliJ

| Busca | O que acha |
| --- | --- |
| `SQS_START` | Índice completo (javadoc em `CreatePortabilityService`) |
| `SQS_` | Todos os marcadores do fluxo |
| `SQS_03_OUTBOX` | Só o INSERT do outbox |
| `SQS_06_CONSUMER` | Entrada do worker / futuro `@SqsListener` |

## Ordem dos breakpoints

| Tag | Arquivo | O que dizer |
| --- | --- | --- |
| `SQS_START` | `CreatePortabilityService` | Índice da apresentação |
| `SQS_01_NO_QUEUE_BEFORE_CREATE` | `CreatePortabilityService` | Fila **não** entra antes do create |
| `SQS_02_SYNC_RESERVE` | `CreatePortabilityService` | Reserva síncrona → `409` imediato |
| `SQS_03_OUTBOX_SAME_TX` | `JdbcPortabilityOperationRepository` | Outbox na mesma TX; anti dual-write |
| `SQS_04_HTTP_202_AFTER_COMMIT` | `PortabilityController` | Operador já tem `operationId` |
| `SQS_05_RELAY_OR_CLAIM` | `JdbcProcessingJobRepository.claimNext` | `SKIP LOCKED` ≈ visibility timeout |
| `SQS_06_CONSUMER_ENTRY` | `CentralPortabilityWorker.tick` | Ponto certo da fila |
| `SQS_07_CONSUMER_HANDLER` | `processClaimed` | Corpo idempotente do consumidor |
| `SQS_08_DELAY_SECONDS` | `reschedulePoll` | `DelaySeconds` / Retry-After |
| `SQS_09_DLQ_EXHAUSTED` | `failTransient` | DLQ / `REQUIRES_REVIEW` |
| `SQS_10_IDEMPOTENT_CONFIRM` | `FinalizeOperationService` | At-least-once no confirm |
| `SQS_11_IDEMPOTENT_REJECT` | `FinalizeOperationService` | At-least-once no reject |

## Fluxo alvo

```text
POST create
  └─ TX Postgres: reserva + operação + INSERT processing_jobs (outbox)   ← SQS_02 / SQS_03
  └─ 202 + operationId                                                   ← SQS_04
       │
       ▼
Relay (Scheduled SKIP LOCKED | Debezium)                                 ← SQS_05
  └─ SQS SendMessage  →  marca outbox publicado
       │
       ▼
@SqsListener  →  SUBMIT / POLL Central  (idempotente)                    ← SQS_06 / SQS_07
```

## SQS checklist (falar em 30s)

- Visibility timeout &gt; processamento (~7s+); estender se precisar.
- Long polling `WaitTimeSeconds=20`, batch 10.
- Standard + idempotência no banco (alta carga); FIFO só se ordem por `operationId` for requisito rígido.
- Limitar concorrência do consumidor; autoscale por `ApproximateNumberOfMessagesVisible`.
