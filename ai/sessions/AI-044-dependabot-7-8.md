# AI-044 — PRs #7 e #8

**Date:** 2026-11-30  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** test-engineering, devsecops, documentation  

## Prompt (redacted)

Resolver as PRs #7 e #8 na mesma sessão. Antes de concluir, testes regressivos e conformidade.

## Decision

#8 entra: `@types/node` 26.6.11. O CI continua em Node 24. O console é bundle de browser; `tsc`, Vitest e oxlint passaram nesse runtime.

#7 entra com Jacoco 0.8.16, Maven Wrapper 3.10.2 e PITest 1.30.2 / plugin 1.2.3. A mutação da API fica no mesmo piso do 1.20 (56% killed, acima de 55). O simulador fica em 28% nos dois motores; esse piso local já falhava e o CI não roda essa mutação.

O pin do Objenesis 3.6 (CVE-2026-116486) vai junto porque já estava no working tree dos mesmos `pom.xml`.

## Validation

```text
portability-api clean verify — unit 62, IT 26, Jacoco 0.8.16 met, BUILD SUCCESS
central-simulator clean verify — unit 10, IT 7, Jacoco met, BUILD SUCCESS
PITest 1.30.2 portability-api — 147 mutations, killed 82 (56%), strength 77%, BUILD SUCCESS
PITest 1.20.0 portability-api — 144 mutations, killed 80 (56%), strength 78%, BUILD SUCCESS
PITest 1.30.2 central-simulator — 105 mutations, killed 29 (28%), strength 76%, BUILD FAILURE (threshold 55)
PITest 1.20.0 central-simulator — mesmos 105/29/28%, BUILD FAILURE
apps/web — vitest 15 passed, tsc -b && vite build ok, oxlint warnings já existentes, exit 0
```

## Remaining risks

- O piso de mutação do simulador continua vermelho fora do CI
- `@types/node` 26 descreve APIs que o Node 24 do CI não tem; o código atual não as usa
