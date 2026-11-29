# AI-037 — Project and API versions on status/health

**Date:** 2026-11-29  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** spring-boot-engineering, api-contract-design, documentation  

## Prompt (redacted)

Analise se a API já adota versionamento de contrato e identifique como ele é aplicado nas rotas, na documentação OpenAPI e nos consumidores.

Se já existir uma convenção, padronize as rotas de negócio conforme o padrão adotado. Caso contrário, implemente versionamento por prefixo de URL, como `/api/v1`, e avalie o impacto sobre os consumidores antes de alterar as rotas existentes.

No health check, exponha a **versão da aplicação em execução** como metadado do build. Preserve a URL, os códigos HTTP e o comportamento das sondas de liveness e readiness. Se o endpoint também precisar informar a versão do contrato da API, use um campo separado, como `apiVersion`.

Alinhe o OpenAPI, os testes de integração e as referências do frontend, do proxy reverso e do API Gateway, onde aplicável. Ao final, liste as rotas afetadas e valide que as chamadas do frontend e as sondas continuam funcionando.

Pedido de follow-up: retornar em **status** a versão da API e do projeto.

## Decision

Contrato **já** usa `/api/v1` (controllers, OpenAPI, Postman, web). Sem rename de rotas de negócio.

| Campo | Significado | Valor típico |
| --- | --- | --- |
| `version` | Projeto / build Maven em execução | `0.1.0-SNAPSHOT` |
| `apiVersion` | Major do contrato / path | `v1` |

Expostos em `GET /api/v1/status` e em `components.application.details` de `GET /actuator/health` (lab: `show-details: always`). Central: só `version` em `/status` e health (paths sem `/api/v1`).

### Rotas afetadas (metadados)

| Rota | Mudança |
| --- | --- |
| `GET /api/v1/status` | + `version`, `apiVersion` |
| `GET /actuator/health` | + detalhes `application` (URL/código iguais) |
| `GET /status` (Central) | + `version` |
| Demais `/api/v1/...` | inalteradas |

## Changes / files

- `build-info` nos dois `pom.xml`
- `ApplicationVersion` / `ApplicationHealthIndicator` + testes
- `RootController` (API + Central)
- OpenAPI platform `/api/v1/status`; README

## Validation

```text
./mvnw -B -Dtest=ApplicationHealthIndicatorTest test  # ambos apps
```

HTTP Compose: NOT_RUN nesta sessão.

## Remaining risks

- `show-details: always` expõe também o componente `db` no lab
