# AI-038 — CI Actions on Node.js 24 (drop Node 20 deprecation warnings)

**Date:** 2026-11-29  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** devsecops  

## Prompt (redacted)

Corrigir warnings de CI: actions ainda em Node.js 20 forçadas para 24 (`pnpm/action-setup@v4`, `actions/upload-artifact@v4`); garantir conformidade.

## Decision

| Antes | Depois | Runtime |
| --- | --- | --- |
| `actions/upload-artifact@v4` (3 usos) | `@v7` | `node24` |
| `pnpm/action-setup@v4` (frontend + compose-smoke) | `@v6` | `node24` |

Já em Node 24 (sem warning): `checkout@v5`, `setup-node@v5`, `setup-java@v5`, CodeQL `v4` init/analyze. Trivy é composite.

## Changes / files

- `.github/workflows/ci.yml`
- `ai/sessions/AI-038-ci-node24-actions.md`

## Validation

NOT_RUN: Actions no tip após push. Runtime confirmado via `action.yml` (`using: node24`) nas tags escolhidas.

## Remaining risks

- `upload-artifact` v4→v7: API de artefato permanece compatível para `name`/`path`/`if-no-files-found`; self-hosted runners precisam ≥ 2.327.1 (lab usa `ubuntu-latest`)
