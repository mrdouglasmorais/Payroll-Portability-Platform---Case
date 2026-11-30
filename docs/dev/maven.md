# Comandos Maven (Java 25)

Cada serviço tem **Maven Wrapper** próprio (`apps/*/mvnw`). Não há POM multi-módulo na raiz. JDK alvo: **Temurin 25** (CI e Dockerfiles).

## Organização dos testes

| Tipo | Sufixo | Plugin | Docker? | Uso |
|---|---|---|---|---|
| Unit | `*Test.java` | Surefire | Não | Domínio, HMAC, mocks |
| Integration | `*IT.java` | Failsafe | Sim (Testcontainers) | Spring + Postgres real |
| Mutation | perfil `-Pmutation` | PITest | Não | Só drivers unitários no domínio |

Logs de teste são **plain WARN** (`src/test/resources/logback-test.xml` + `application.properties`) — sem JSON ECS barulhento.

## Atalhos (raiz)

```bash
./scripts/quality-unit.sh portability-api      # só *Test
./scripts/quality-it.sh portability-api        # só *IT (Docker)
./scripts/quality-verify.sh                    # unit + IT + Jacoco ≥80% (ambos módulos)
./scripts/quality-verify.sh portability-api
./scripts/quality-mutation.sh portability-api  # PITest domínio; HTML em target/pit-reports/
./scripts/quality-mutation.sh central-simulator
./scripts/install-git-hooks.sh                 # pre-commit format / pre-push clean verify
```

## Portability API

```bash
cd apps/portability-api

./mvnw -B -Punit test            # unit only
./mvnw -B verify                 # unit + IT + Jacoco ≥80% + package
./mvnw -B clean verify           # limpa target/ antes (evita "Application 2.class")
./mvnw -B spotless:apply
./mvnw -B spotless:check
./mvnw -B -Pmutation clean test org.pitest:pitest-maven:mutationCoverage
./mvnw -B -Dtest=ArchitectureTest,HmacSignerTest test
./mvnw -B -Dit.test=PortabilityApiWebIT,CreatePortabilityServiceIT verify
./mvnw -B -DskipTests package
./mvnw spring-boot:run           # :8080
```

Relatórios:

- Jacoco: `target/site/jacoco/index.html`
- Surefire: `target/surefire-reports/`
- Failsafe: `target/failsafe-reports/`
- PITest: `target/pit-reports/index.html`

## Central simulator

```bash
cd apps/central-simulator

./mvnw -B -Punit test
./mvnw -B verify
./mvnw -B clean verify
./mvnw -B spotless:apply
./mvnw -B spotless:check
./mvnw -B -Pmutation clean test org.pitest:pitest-maven:mutationCoverage
./mvnw -B -Dtest=FaultSelectorTest,HmacCanonicalTest test
./mvnw -B -Dit.test=CentralHmacIT verify
./mvnw -B -DskipTests package
./mvnw spring-boot:run           # :8081
```

## Quality gates

| Gate | Onde | Notas |
|---|---|---|
| Spotless | pre-commit + CI `spotless:check` | `ratchetFrom origin/main` |
| Jacoco line ≥ 80% | `mvn verify` + pre-push + CI | Unit **+** IT combinados |
| PITest (domínio) | `-Pmutation` + CI `main` / label `mutation` | Threshold 55% só na `portability-api`. O mesmo piso no `central-simulator` não fecha (28% killed / 76% test strength em 1.20 e 1.30) e não entra no CI |
| Hooks | `./scripts/install-git-hooks.sh` | pre-push usa `clean verify` |

Pular pre-push uma vez: `SKIP_QUALITY_HOOKS=1 git push`.

## Da raiz do repositório

```bash
./apps/portability-api/mvnw -B -f apps/portability-api/pom.xml verify
./apps/central-simulator/mvnw -B -f apps/central-simulator/pom.xml verify
```

## Pré-requisitos

| Necessidade | Motivo |
|---|---|
| Docker | Failsafe `*IT` (Testcontainers) |
| Java 25 | `java.version` nos POMs |

## O que não documentar como “Maven”

Frontend: `pnpm` em `apps/web`. E2E: `tests/e2e`. Carga: `./scripts/run-k6-m6.sh`. OpenAPI: Redocly CLI (README raiz).
