# Postman — preparação para exame / entrevista

Collections alinhadas a `contracts/openapi/platform.yaml` e `central.yaml`.

## Importar

Collection em formato Postman filesystem (YAML sob `Payroll Portability Platform/`).

1. Postman → **Import** → pasta `postman/` (ou abra via Postman filesystem / sync da pasta).
2. Environment: `Local Lab.environment.yaml` — ative **Local Lab**.
3. Suba o lab (`docker compose up` ou API em `:8080` / Central em `:8081`).

## Personas da entrevista (seeds)

| Persona | `beneficiarioId` | Contato (rótulo lab) | Parcelas canônicas |
| --- | --- | --- | --- |
| Douglas Morais | `ben-douglas` | mr.douglasmorais23@gmail.com | `parcela-douglas-1..3` |
| Thalisson Estrela Lopes | `ben-thalisson` | thalissone@cielo.com.br | `parcela-thalisson-1..2` |
| Larissa Carpinetti Goncalves | `ben-larissa` | larissa.goncalves@cielo.com.br | `parcela-larissa-1..2` |
| Juliana Freitas | `ben-juliana` | juliana.freitas@byintera.com | `parcela-juliana-1..2` |

Falhas determinísticas (mesma regra de sufixo do lab):

| Cenário | ID | Parcela |
| --- | --- | --- |
| Rejeição de negócio | `ben-douglas-reject` | `parcela-douglas-reject-1` |
| 503 / indisponível | `ben-larissa-503` | `parcela-larissa-503-1` |
| Timeout | `ben-thalisson-timeout` | `parcela-thalisson-timeout-1` |

Migration: `V12__interview_persona_seeds.sql`.  
Volume já migrado sem V12: `./scripts/lab-seed-interview-personas.sh`.

## Roteiro sugerido (10–15 min)

1. **Personas → Usar Douglas** (define variáveis).
2. **Platform → 01 Autorizar** → copia `autorizacaoId`.
3. **02 Agenda** → escolha uma parcela `OPEN` e cole em `parcelaId` (ou use o test script).
4. **03 Criar portabilidade** → `202` + `operationId`.
5. **04 Status** (repita até `CONFIRMADA`) → **05 Eventos** → **06 Histórico**.
6. **Negativos**: idempotência replay / 409; **Falhas**: reject / 503.

## Platform vs Central

- **Platform** (`:8080`): rotas de operador **sem** HMAC — use no exame do fluxo de negócio.
- **Central** (`:8081`): pasta com pre-request HMAC (`X-Signature`, `X-Timestamp`, `X-Nonce`, `X-Key-Id`) — use para defender ADR-009.

Segredo lab padrão: `local-test-hmac-secret` / key `local-test-key` (não é produção).

## Contratos

- Platform: `GET/POST` em `/api/v1/...` — ver OpenAPI.
- Central: paths sem prefixo `/api` — HMAC obrigatório.
- Header `Idempotency-Key` obrigatório no `POST` de portabilidade (platform e Central).
