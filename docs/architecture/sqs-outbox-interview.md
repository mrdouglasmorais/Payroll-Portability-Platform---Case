# Fila SQS + outbox — roteiro de entrevista

Marcador no código: busque `INTERVIEW / SQS` (IntelliJ → Find in Files).

## Ordem dos breakpoints

| # | Arquivo | O que dizer |
| --- | --- | --- |
| 1 | `CreatePortabilityService` (reserva) | Fila **não** entra aqui. Reserva síncrona → `409` imediato. |
| 2 | `JdbcPortabilityOperationRepository.insertAtomicCreate` (`processing_jobs`) | Outbox na mesma TX. Dual-write sem outbox = commit≠publish. |
| 3 | `PortabilityController` (return `202`) | Operador já tem `operationId`; async só depois do commit. |
| 4 | `JdbcProcessingJobRepository.claimNext` | Hoje: `SKIP LOCKED` + lease ≈ ReceiveMessage + visibility timeout. |
| 5 | `CentralPortabilityWorker.tick` | Ponto certo da fila: vira `@SqsListener`; relay publica o outbox. |
| 6 | `reschedulePoll` / `failTransient` → `EXHAUSTED` | `DelaySeconds` / DLQ (`maxReceiveCount`) ↔ retry / `REQUIRES_REVIEW`. |
| 7 | `FinalizeOperationService.saveOutcomeIfPending` | At-least-once: UPDATE condicional + Idempotency-Key na Central. |

## Fluxo alvo

```text
POST create
  └─ TX Postgres: reserva + operação + INSERT processing_jobs (outbox)
  └─ 202 + operationId
       │
       ▼
Relay (Scheduled SKIP LOCKED | Debezium)
  └─ SQS SendMessage  →  marca outbox publicado
       │
       ▼
@SqsListener  →  SUBMIT / POLL Central  (idempotente)
```

## SQS checklist (falar em 30s)

- Visibility timeout &gt; processamento (~7s+); estender se precisar.
- Long polling `WaitTimeSeconds=20`, batch 10.
- Standard + idempotência no banco (alta carga); FIFO só se ordem por `operationId` for requisito rígido.
- Limitar concorrência do consumidor; autoscale por `ApproximateNumberOfMessagesVisible`.
