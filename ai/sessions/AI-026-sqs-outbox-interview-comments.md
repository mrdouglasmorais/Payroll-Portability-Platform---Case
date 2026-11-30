# AI-026 — Comentários INTERVIEW/SQS (outbox + fila)

**Date:** 2026-11-28  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** async-processing, distributed-systems, documentation, ai-governance  

## Prompt (redacted)

Modo debug/apresentação IntelliJ: marcar onde entraria fila SQS; ponto certo entre gravação e worker (não antes do create); dual-write / outbox; práticas SQS.

## Constraints

- Sem implementar SQS de verdade — só comentários + ADR/doc de roteiro.
- Reserva/create continuam síncronos; outbox = `processing_jobs`.

## Changes / files

- `CreatePortabilityService`, `PortabilityController`, `JdbcPortabilityOperationRepository`
- `CentralPortabilityWorker`, `JdbcProcessingJobRepository`, `FinalizeOperationService`
- `docs/adr/ADR-006`, `docs/architecture/sqs-outbox-interview.md`, README

## Validation

NOT_RUN (comentários/docs only).

## Remaining risks

- Comentários podem envelhecer se o worker mudar de pacote — manter marcadores `SQS_START` / `SQS_01`…`SQS_11`.
