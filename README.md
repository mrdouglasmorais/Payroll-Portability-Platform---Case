# Plataforma de Portabilidade de Folha

**Author:** Douglas Morais ([@mrdouglasmorais](https://github.com/mrdouglasmorais))

Simulação de portabilidade de descontos em folha (Java/Spring Boot + React + PostgreSQL) com Central de Convênios simulada. Dados sintéticos apenas.

**Avaliador:** comece por [docs/comece-aqui.md](docs/comece-aqui.md) (uma página).

Docs (PT): [Notion](https://app.notion.com/p/424e56450c38818bb71fc51de037a438?v=424e56450c388121ab7f000c7541fddc&t=424e56450c3880448a0200a9a19721d3) · [Miro — começar no mapa 00](https://miro.com/app/board/uXjVEJ1cEDw=/?share_link_id=843643210573&moveToWidget=3458764691629361954) · [DBML](docs/architecture/data-model.md) · [AGENTS.md](AGENTS.md)

## Início rápido (local)

Requisito: Docker Desktop (ou Engine + Compose).

```bash
git clone https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case.git
cd Payroll-Portability-Platform---Case
cp .env.example .env
docker compose up --build -d
```

Espere os healthchecks e abra:

| O quê | URL |
| --- | --- |
| Console | http://localhost:5173 |
| API health | http://localhost:8080/actuator/health (`version` = projeto, `apiVersion` = `v1`) |
| API status | http://localhost:8080/api/v1/status (`version` + `apiVersion`) |
| Central health | http://localhost:8081/actuator/health (`version` = projeto) |
| Grafana (logs / traces / métricas) | http://127.0.0.1:3000 |
| Prometheus scrape UI | http://127.0.0.1:9090 |

Demo: no console use `ben-ui` / `conv-1` → autorize → escolha parcela → envie → acompanhe até **Confirmada**.

Parar: `docker compose down` · reset total: `docker compose down -v`

Sem Docker (JDK 25 + 2 Postgres + pnpm): [docs/dev/maven.md](docs/dev/maven.md) e seção *Rodando sem Docker* abaixo. Debug + k6: [runbook IntelliJ](docs/runbooks/load-test-intellij-debug.md). Breakpoints da jornada (`SEQ_*`).

## Observabilidade local

Compose sobe `otel-lgtm` (Grafana + Tempo + OTLP em `:4318`). Apps exportam traces/métricas via OTLP; logs vão em **JSON ECS no stdout** (ADR-014 — **sem Loki/OTLP logs**).

```bash
# Já coberto por: docker compose up --build -d
open http://127.0.0.1:3000   # admin / valor de GRAFANA_ADMIN_PASSWORD
```

Dashboard home: **Portability — Traceability** (saúde → throughput/error rates → outcomes → worker → latência → Tempo → **correlationId/stdout** → USE). Compacto: **Portability — Ops**.

Como achar gaps:

1. **Throughput / error %** — painéis RED + ratio 5xx / Central fail (ou Prometheus `:9090`).
2. **Trace** — Tempo → `portability.job` (attrs `correlation.id` / `operation.id`).
3. **Logs** — variável `correlationId` no Grafana + `docker compose logs portability-api | rg -F '<correlationId>'`.

Catálogo: [docs/architecture/observability.md](docs/architecture/observability.md). IDE texto: `SPRING_PROFILES_ACTIVE=local`.

## Visão geral

Opt-in → agenda → criação com reserva/idempotência → worker SUBMIT/POLL → confirmação assíncrona. Conta de recebimento só muda após `CONFIRMADA`. Auditoria oficial = `operation_events` (não o log).

## Arquitetura (resumo)

`portability-api` + `central-simulator` + React; dois PostgreSQL; jobs com lease (sem broker). Ver [overview](docs/architecture/overview.md) e ADRs.

## Rodando sem Docker

Dois Postgres (plataforma `:5432`, Central `:5433`), `.env.example`, depois:

```bash
# Terminal 1 — Central
cd apps/central-simulator
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/central
export SPRING_DATASOURCE_USERNAME=central SPRING_DATASOURCE_PASSWORD=central
export CENTRAL_HMAC_SECRET=local-test-hmac-secret CENTRAL_HMAC_KEY_ID=local-test-key
export SERVER_PORT=8081
./mvnw spring-boot:run

# Terminal 2 — API
cd apps/portability-api
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/portability
export SPRING_DATASOURCE_USERNAME=portability SPRING_DATASOURCE_PASSWORD=portability
export CENTRAL_BASE_URL=http://localhost:8081
export CENTRAL_HMAC_SECRET=local-test-hmac-secret CENTRAL_HMAC_KEY_ID=local-test-key
export APP_PORTABILITY_ASSIGNEE_CREDITOR=creditor-x
export SERVER_PORT=8080
./mvnw spring-boot:run

# Terminal 3 — UI
cd apps/web && pnpm install && pnpm dev
```

Variáveis: [`.env.example`](.env.example).

## Dados de demonstração (sintéticos)

Inventário canônico (demos/E2E/k6): ver [docs/architecture/seed-inventory.md](docs/architecture/seed-inventory.md).

| Beneficiário | Parcelas | Uso |
| --- | --- | --- |
| `ben-ui` / `conv-1` | `parcela-ui-1..4` | Console / Playwright |
| `ben-001` / `conv-1` | `parcela-seed-1..2`, `parcela-load-01..20` | E2E dual-stack / k6 |
| `ben-recover` / `conv-1` | `parcela-recover-1..2` | Recuperação / restart |
| `ben-luke` / `ben-han` / `ben-leia` / `ben-rey` | `parcela-{alias}-*` | Entrevista / Postman (`V12`, aliases Star Wars) |
| Sufixos `*-reject`, `*-503`, `*-timeout` | parcelas de falha + sufixo | Falhas **determinísticas** na Central |

**Clean seed não está disponível** como migration/script executável. `V11` é só marcador documental (no-op). `parcela-seed-3`/`ben-002` podem existir no histórico `V2` e não entram no inventário canônico.

Após uma confirmação, **não reabra parcialmente** parcelas `PORTED`. Em lab descartável: `./mvnw -Plab-wipe` (equivale a `docker compose down -v`). Sem wipe, parcelas OPEN extras (não reabre PORTED): `./mvnw -Plab-seed-ui` / `./mvnw -Plab-seed-interview`.

### Atalhos Maven (lab)

Fachada na raiz (`pom.xml` + `./mvnw`) — não agrega os apps Spring Boot.

| Comando | Efeito |
| --- | --- |
| `./mvnw -Plab-help` | Lista atalhos e política (default) |
| `./mvnw -Plab-seed-interview` | Personas de entrevista (`scripts/lab-seed-interview-personas.sh`) |
| `./mvnw -Plab-seed-ui` | Parcelas OPEN extras para `ben-ui` |
| `./mvnw -Plab-seed-load-reject` | Parcelas OPEN `parcela-reject-load-*` para k6 M6 (reject) |
| `./mvnw -Plab-sync-auth` | Sincroniza autorizações Central ← consents platform |
| `./mvnw -Plab-reset` | Explica reset; **recusa** reopen financeiro |
| `./mvnw -Plab-wipe` | `docker compose down -v` (lab descartável) |

Sufixo opcional: `./mvnw -Plab-seed-interview -Dlab.suffix=demo1`.

Postman (exame): [`postman/README.md`](postman/README.md).

### Flyway V8 / V9 / V11 / V12 (Central)

- `V8` historicamente reabriu parcelas de demo no migrate e ainda roda em instalação limpa.
- `V9` / `V11` são marcadores de política (no-op); **não** apagam nem reabrem seeds.
- `V12` adiciona personas de entrevista (`ben-luke` / `ben-han` / `ben-leia` / `ben-rey`) + twins de falha.
- Reset seguro = volumes descartáveis ou `scripts/lab-reset-demo-parcels.sh`.

## Como demonstrar

### Cenário A — Portabilidade confirmada

1. Abra http://localhost:5173  
2. Autorize `ben-ui` / `conv-1`  
3. Selecione parcela OPEN → conta destino → revisão → envio  
4. Timeline até **Confirmada**; conta só então é efetivada  

### Cenário B — Rejeição de negócio

1. Beneficiário com sufixo `-reject` **ou** header `X-Sim-Fault: REJECT`  
2. Timeline termina **Rejeitada**; conta efetiva anterior preservada  

### Cenário C — Falha técnica (não é rejeição)

1. Sufixos `-503` / timeout, `CENTRAL_FAULT_RATE` em demo, ou Central indisponível  
2. Operação permanece não terminal / `REQUIRES_REVIEW`  
3. Worker faz retry; sem `REJEITADA` falsa  

### Cenário D — Idempotência

1. Mesmo payload + mesma `Idempotency-Key` → mesmo `operationId`  
2. Mesma chave + payload diferente → HTTP 409  
3. Disputa de **duas abas** pela mesma parcela (chaves diferentes) → um `202` e um `409` (nunca `500`)

## Falhas na Central: dois modos

| Modo | Como ativar | Uso |
| --- | --- | --- |
| Determinístico | Sufixo do beneficiário (`-reject`, `-503`, `-timeout`) ou header `X-Sim-Fault` | CI, dual-stack, demos reproduzíveis |
| Probabilístico (opcional) | `CENTRAL_FAULT_RATE=0.2` + `CENTRAL_FAULT_SEED=42` | Simular “falhas ocasionais” do enunciado |

Precedência: header → sufixo → sorteio. O padrão é `CENTRAL_FAULT_RATE=0` para a esteira permanecer determinística.

## Assinatura HMAC (headers, não no corpo)

O esboço do PDF sugere `assinatura` no JSON. Aqui a assinatura vai nos headers (`X-Signature`, `X-Timestamp`, `X-Nonce`, `X-Key-Id`): o corpo permanece só negócio e evita assinar um documento que contém a própria assinatura. Detalhes: [ADR-009](docs/adr/ADR-009-hmac.md).

## Como rodar os testes

Canônico Maven (unit / IT / mutação / Spotless / hooks): [docs/dev/maven.md](docs/dev/maven.md).

### Organização

| Tipo | Como | Docker? |
| --- | --- | --- |
| Unit (`*Test`) | Surefire / `./scripts/quality-unit.sh <módulo>` | Não |
| Integration (`*IT`) | Failsafe + Testcontainers / `./scripts/quality-it.sh <módulo>` | Sim |
| Verify + Jacoco ≥80% | `./mvnw -B verify` ou `./scripts/quality-verify.sh` | Sim (IT) |
| Mutação (PITest domínio) | `./scripts/quality-mutation.sh <módulo>` · perfil `-Pmutation` | Não |
| Frontend | `pnpm test` / `pnpm build` em `apps/web` | Não |
| Contratos | Redocly CLI nos OpenAPI | Não |
| E2E / recuperação | scripts abaixo + Playwright | Compose |

### Quality gates (local + CI)

| Gate | Onde | Notas |
| --- | --- | --- |
| Spotless (Java) + oxlint (web) | **pre-commit** + CI `spotless:check` | Formatação/lint rápidos |
| Jacoco line ≥ 80% | `mvn verify` + **pre-push** + CI | Unit **+** IT juntos |
| PITest (domínio) | `-Pmutation` + CI em `main` **ou** label PR `mutation` | Threshold 55%; só drivers unitários; **não** roda em todo PR |
| Hooks | `./scripts/install-git-hooks.sh` → `.githooks/` | pre-commit format; pre-push `clean verify` |

```bash
./scripts/install-git-hooks.sh   # uma vez por clone
# Pular pre-push uma vez: SKIP_QUALITY_HOOKS=1 git push
```

### Comandos (smoke de qualidade)

```bash
./scripts/quality-verify.sh                  # ambos backends: unit + IT + Jacoco ≥80%
./scripts/quality-mutation.sh portability-api
./scripts/quality-mutation.sh central-simulator
# Relatórios: apps/*/target/site/jacoco/ · apps/*/target/pit-reports/

cd apps/portability-api && ./mvnw -B verify && cd ../..
cd apps/central-simulator && ./mvnw -B verify && cd ../..
cd apps/web && pnpm install && pnpm test && pnpm build && cd ../..

npx --yes @redocly/cli@1.34.5 lint --config redocly.yaml \
  contracts/openapi/platform.yaml contracts/openapi/central.yaml

# Compose saudável
./tests/e2e/dual-stack.sh
./tests/e2e/timeout-recovery.sh
./tests/e2e/process-kill-recovery.sh

cd tests/e2e && pnpm install && pnpm exec playwright install chromium && pnpm test && cd ../..
```

Cobertura de recuperação:

| Script | Cobre | Não cobre |
| --- | --- | --- |
| `timeout-recovery.sh` | Protocolo local perdido após aceite; mesma chave restaura | Morte exata no meio do HTTP |
| `process-kill-recovery.sh` | SIGKILL **depois** de persistir `central_protocol` | Janela crítica: Central aceitou e protocolo local ainda não durável |

Mitigação da janela pré-persistência: reutilizar a mesma `Idempotency-Key` + [runbook de reconciliação](docs/runbooks/reconciliation.md).

## Como a Central funciona

Serviço Spring Boot independente, banco próprio. Contrato sugerido (`/autorizacoes`, agenda, `202` + protocolo, status com `204` + `Retry-After`). Assina/verifica HMAC, idempotência por **hash do corpo bruto** (enquanto a plataforma usa fingerprint **semântico** — [ADR-005](docs/adr/ADR-005-idempotency.md)), reserva parcelas, atrasa confirmação e injeta falhas. A plataforma **não** segura transação de banco aberta durante chamadas HTTP à Central.

Divergências conscientes do esboço PDF (ex.: agenda `OPEN` vs `ABERTA`, conta achatada na borda): [contract-divergences.md](docs/architecture/contract-divergences.md).

### Status técnico vs negócio

- Negócio: `PENDENTE` / `CONFIRMADA` / `REJEITADA`.
- Job: `FAILED` = falhou com **retry** ainda elegível; `EXHAUSTED` = retries esgotados.
- `processing.status = REQUIRES_REVIEW` na API é **derivado** de `EXHAUSTED` (não é coluna de negócio).

## O que faria com mais tempo

- Autenticação do operador e controle de acesso por operação
- Rotação de chave HMAC e mTLS entre plataforma e Central
- Outbox + SQS (relay) no lugar do poll de `processing_jobs` — roteiro: [docs/architecture/sqs-outbox-interview.md](docs/architecture/sqs-outbox-interview.md) (busque `SQS_START` / `SQS_`)
- Workers em lote (claim N jobs por ciclo)
- Painel de reconciliação para `REQUIRES_REVIEW`
- Política de retenção de dados pessoais / PII
- Estudos de capacidade (soak) além do smoke k6 de laboratório

## Limitações conhecidas

- Laboratório: sem bancos reais, sem SSO de operador
- `V8` permanece no histórico Flyway da Central; `V9` não a desfaz
- Kill de processo cobre pós-persistência do protocolo; janela pré-persistência é residual documentado
- Acessibilidade automatizada é smoke (axe + teclado), não certificação WCAG 2.2 AA integral
- Contadores Prometheus são operacionais — fonte contábil = Postgres + trilha de auditoria
- Consentimento: `POST /api/v1/autorizacoes/revogar` marca `REVOKED` na plataforma; canal/evidência do opt-in e revoke na Central ficam como limitação (SPEC-001)
- Volumes de lab com `V12` da Central já aplicada: se o checksum Flyway mudar após ajuste de comentário, usar `flyway repair` (não reescrever histórico git)

## Trade-offs considerados

- **Monólito modular vs microsserviços** — módulos por feature com ports/adapters no mesmo deploy reduz custo operacional do case; limites guardados por ArchUnit. [ADR-002](docs/adr/ADR-002-modular-monolith.md).
- **Jobs no Postgres vs broker** — tabela `processing_jobs` com lease/fence evita dual-write e atende o enunciado; SQS/outbox documentado como evolução. [ADR-006](docs/adr/ADR-006-persistent-jobs.md).
- **Polling vs webhook** — o contrato da Central sugere `202` + status com `Retry-After`; polling persistente com backoff cabe no lab. [ADR-010](docs/adr/ADR-010-polling.md).
- **JDBC vs JPA** — SQL explícito e `NUMERIC`/`timestamptz` sem ORM mantém invariantes financeiras legíveis e testáveis. [ADR-003](docs/adr/ADR-003-postgresql.md).
- **HMAC no header vs no corpo** — assinatura em headers deixa o JSON só com negócio e evita autoassinatura do campo `assinatura`. Falha de HMAC na Central é **401**; 403/409 ficam para negócio. [ADR-009](docs/adr/ADR-009-hmac.md).
- **Falhas determinísticas vs probabilísticas** — sufixos/`X-Sim-Fault` para CI; `CENTRAL_FAULT_RATE` opcional para demos “ocasionais”. [ADR-004](docs/adr/ADR-004-central-simulator.md).
- **Hash semântico (plataforma) vs hash bruto (Central)** — fingerprint canônico na plataforma; Central hasheia o corpo bruto como sistema externo. [ADR-005](docs/adr/ADR-005-idempotency.md).
- **Corte local vs Central como SoT** — corte D-x no create e na **primeira** SUBMIT; reenvios (aceite perdido) sempre repetem a mesma chave e deferem à Central; depois de `CONFIRMADA`, confirma localmente (alerta se o corte já passou). [ADR-007](docs/adr/ADR-007-state-machine.md).

## Decisões arquiteturais

Comece pelo Miro no [mapa 00](https://miro.com/app/board/uXjVEJ1cEDw=/?share_link_id=843643210573&moveToWidget=3458764691629361954) e pelo índice em [system-design.md](docs/architecture/system-design.md). ADRs em `docs/adr/`. Detalhes: [idempotência](docs/architecture/idempotency-and-integrity.md), [lease do worker](docs/architecture/worker-lease.md), [observabilidade](docs/architecture/observability.md), [modelo de dados](docs/architecture/data-model.md), [Maven](docs/dev/maven.md), [vulnerabilidades de dependência (Mend + Dependabot)](docs/security/dependency-vulnerabilities.md).

Supply chain: Dependabot alerts + security updates no GitHub; version updates semanais (Maven / npm / Actions) em [`.github/dependabot.yml`](.github/dependabot.yml); Trivy + CodeQL no CI.

## Bibliotecas externas utilizadas e justificativas

Somente dependências de produto/teste relevantes ao case (não lista transitivas do Spring Boot). Fontes: `apps/*/pom.xml`, `apps/web/package.json`, `tests/e2e/package.json`, `redocly.yaml`.

### Backend (portability-api e central-simulator)

| Biblioteca | Por quê |
| --- | --- |
| Spring Boot (Web + Jetty, Validation, JDBC, Actuator) | HTTP + validação + SQL sem ORM; Jetty 12 no lugar do Tomcat embed (CVE Mend — ver [doc](docs/security/dependency-vulnerabilities.md)); health/métricas |
| Flyway (+ flyway-database-postgresql) | Migrações versionadas e reprodutíveis nos dois Postgres |
| PostgreSQL JDBC (`42.7.15`, override do BOM) | Persistência tipada (`NUMERIC`/`timestamptz`); floor pós-CVE do driver 42.7.14 |
| Micrometer Prometheus | Contadores RED/USE scrapeáveis; fonte contábil continua sendo o banco + auditoria |
| Spring OpenTelemetry | Traces OTLP correlacionados API↔Central no stack LGTM local |
| JUnit 5 (via spring-boot-starter-test) | Testes de domínio, integração e contratos HTTP |
| Testcontainers (JUnit + PostgreSQL) | Postgres real nos testes de integração (Flyway, reserva, lease) |
| Jacoco | Gate de cobertura de linha ≥80% em `verify` / pre-push / CI |
| PITest | Mutação no domínio (perfil `-Pmutation`; CI em `main` ou label `mutation`) |
| Spotless | Formatação Java (pre-commit + CI) |
| ArchUnit | Guarda limites hexagonais (domínio sem Spring/JPA/HTTP) |

### Frontend (`apps/web`)

| Biblioteca | Por quê |
| --- | --- |
| React 19 + Vite + TypeScript | Console tipado, build rápido, HMR no Compose |
| @tanstack/react-query | Cache/refetch do acompanhamento assíncrono sem estado global ad hoc |
| Vitest + Testing Library + jsdom | Testes de fluxo/UI no Node, alinhados ao comportamento do operador |
| oxlint | Lint rápido no CI local sem ESLint monolítico |

### Contratos, E2E e qualidade

| Biblioteca / ferramenta | Por quê |
| --- | --- |
| Redocly CLI | Lint OpenAPI da plataforma e da Central no CI |
| Playwright | E2E do console contra stack Compose |
| @axe-core/playwright | Smoke de acessibilidade (não certificação WCAG integral) |

Stack de observabilidade local (Grafana/Tempo via `otel-lgtm`, Prometheus scrape; logs = stdout ECS) está no Compose; não são libs da aplicação.

## Harness de IA

O desafio pede uso auditável de IA. Skills em `.agents/skills/`; evidências em `ai/sessions/`. Humanos aprovam commits e invariantes financeiras. Exemplos de correção/rejeição de sugestões da IA: [ai/README.md](ai/README.md).

## Evidência do tip publicado

| Campo | Valor |
| --- | --- |
| SHA (tip `main`) | `dc7fed0a438de39519b0c37fa13b31c855c54909` |
| CI no tip `main` | [SUCCESS — run 46679473490](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/actions/runs/46679473490) (merge do [#17](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/17)) |
| Histórico recente | [#16](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/16) `128b003` — [run 46656611151](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/actions/runs/46656611151); [#15](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/pull/15) `fd6ce42` — [run 46550978107](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/actions/runs/46550978107) |

Não declare CI verde para commits ainda não publicados **nem** para tip com Actions vermelho. Após o merge deste PR de tip, atualize esta tabela para o novo SHA da `main`.
