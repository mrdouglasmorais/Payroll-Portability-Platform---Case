# AI-028 — Grafana: correlationId, error rates, sem Loki

**Date:** 2026-11-28  
**Branch:** `feat/lab-complements-interview`  
**Skills:** observability-engineering, documentation, ai-governance  

## Prompt (redacted)

Melhorias no painel Grafana: rastreio por correlationId, taxas de erro; se Loki não está em uso, remover.

## Decision

Loki **não** tem ingestão (ADR-014: sem OTLP logs). Remover painel Loki do Traceability; documentar stdout + variável `correlationId`. Worker passa a expor `span.correlation.id` / `operation.id` (high-cardinality span attrs, não metric labels).

## Changes

- `infrastructure/grafana/dashboards/portability-traceability.json` — sem Loki; error ratios; template `correlationId`; Tempo TraceQL por `span.correlation.id`
- `portability-ops.json` — row Error rates
- `CentralPortabilityWorker` — highCardinalityKeyValue correlation/operation
- `docs/architecture/observability.md`, ADR-014, README

## Validation

JSON dashboards parse OK. Grafana reload: `docker compose restart otel-lgtm` (NOT_RUN até restart local). Worker unit tests: NOT_RUN this turn.
