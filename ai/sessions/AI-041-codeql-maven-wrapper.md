# AI-041 — CodeQL no main falhou ao baixar o Maven

**Date:** 2026-11-30  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** devsecops  

## Prompt (redacted)

A pipeline quebrou depois do merge na main.

## Decision

O job `codeql` do run 46454965553 falhou em `wget` do `apache-maven-3.9.11-bin.zip`. O `init` do CodeQL liga `LD_PRELOAD` antes do `mvnw`, e o wrapper baixa o Maven com wget. Os outros jobs passaram. O wrapper passa a instalar a distribuição antes do init.

## Changes / files

- `.github/workflows/ci.yml`
- `ai/sessions/AI-041-codeql-maven-wrapper.md`

## Validation

`gh run rerun 46454965553 --failed` disparado no run quebrado. O workflow novo ainda não está na main.

## Remaining risks

- O rerun usa o workflow antigo; se o wget falhar de novo, só o commit deste ajuste evita o fetch sob o tracer
