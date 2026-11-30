# ADR-006: persistent-jobs

Status: Accepted

## Context
Technical challenge requires durable async work without holding DB transactions across HTTP calls to the Central.

## Decision
Transactional job table with lease, fencing token, `next_run_at`, and technical statuses.

### Technical statuses (naming)

| Status | Meaning |
| --- | --- |
| `PENDING` | Aguardando claim |
| `RUNNING` | Lease ativo |
| `FAILED` | Última tentativa falhou; **ainda há retry** (`next_run_at` no futuro) — o job continua elegível a claim |
| `SUCCEEDED` | Trabalho técnico concluído |
| `EXHAUSTED` | Retries esgotados; API deriva `processing.status=REQUIRES_REVIEW` (não é rejeição de negócio) |

`FAILED` ≠ terminal financeiro. Não confundir com `EXHAUSTED` / `REQUIRES_REVIEW`.

## Alternative
Kafka / SQS or in-memory scheduler.

## Where an SQS queue would plug in (interview)

**Not before create.** Reservation + operation + outbox row stay in one Postgres transaction so the operator gets immediate `202`/`operationId` or `409`.

**Yes between outbox and worker.** Today `processing_jobs` *is* the outbox and `CentralPortabilityWorker` polls it (`SKIP LOCKED` + lease). Evolution:

1. Keep writing `processing_jobs` in `insertAtomicCreate` (same TX).
2. Relay publishes to SQS and marks published (`@Scheduled` + `SKIP LOCKED`, or Debezium CDC).
3. `@SqsListener` consumers run SUBMIT/POLL (same logic as today’s worker).

Avoid dual-write (DB + `SendMessage` in one method without outbox). Mapings: visibility timeout ↔ lease; `maxReceiveCount`/DLQ ↔ `EXHAUSTED`/`REQUIRES_REVIEW`; `DelaySeconds` ↔ `next_run_at` / Retry-After; Standard queue + DB idempotency preferred for throughput.

Search codebase markers: `SQS_START` (índice) or `SQS_` (todos). See [sqs-outbox-interview.md](../architecture/sqs-outbox-interview.md).

## Consequences
Atomic enqueue with operation create; polling overhead; ops must distinguish retryable `FAILED` from `EXHAUSTED`.

## Revisit
Broker + outbox relay when volume justifies (see README “mais tempo”).
