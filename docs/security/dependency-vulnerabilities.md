# Dependency vulnerabilities (Mend / IDE)

Registro das vulnerabilidades apontadas pelo Mend.io (JetBrains Package Checker) nos `pom.xml` do backend e da remediação aplicada neste laboratório.

**Contexto:** Spring Boot `4.2.0` gerencia versões que, em 2026-11, ficaram abaixo do floor de vários CVEs publicados após o release. Não há Boot patch (`4.2.1+`) disponível no Central no momento da remediação.

**Apps:** `apps/portability-api`, `apps/central-simulator`.

## Resumo da remediação

| Achado Mend | Coordenada afetada | Decisão |
| --- | --- | --- |
| Tomcat embed (vários CVE, incl. [CVE-2026-116561](https://www.mend.io/vulnerability-database/CVE-2026-116561/)) | `tomcat-embed-core` / `websocket` `11.0.27` (BOM Boot) | Remover Tomcat; runtime **Jetty 12.1.15** + **Expressly 6.0.0** para EL |
| PostgreSQL JDBC (SQLi / parser) | `org.postgresql:postgresql` `42.7.14` (BOM) | Override `<postgresql.version>42.7.15</postgresql.version>` |
| `android-json` DoS (aninhamento) | `com.vaadin.external.google:android-json` (teste via JSONAssert) | Excluir; substituir por `org.json:json:20260814` (teste) |
| Commons Codec (Blake3 docs / KDF) | `commons-codec` `1.22.1` (teste via Testcontainers) | Override `<commons-codec.version>1.23.0</commons-codec.version>` |
| Objenesis ([CVE-2026-116486](https://www.mend.io/vulnerability-database/CVE-2026-116486/)) | `org.objenesis:objenesis` `3.3` (teste via Mockito) | `dependencyManagement` em **3.6** |

Validação local (unit): `./mvnw -B -f apps/portability-api/pom.xml -Punit test` e equivalente em `central-simulator` — **PASS**. Árvore sem `org.apache.tomcat.embed:*`.

## Tomcat (runtime) — CVE-2026-116561 e família

### CVE-2026-116561 (referência Mend)

- **Fonte:** [Mend CVE-2026-116561](https://www.mend.io/vulnerability-database/CVE-2026-116561/)
- **CWE:** CWE-460 (Improper Cleanup on Thrown Exception)
- **Efeito:** após `AuthException` em `secureResponse()` (Jakarta Authentication), Tomcat podia enviar HTTP **200** em vez de **500**
- **Afetados (embed 11.x):** `org.apache.tomcat.embed:tomcat-embed-core` `>=11.0.0-M1` e `<11.0.29`
- **Fix Apache:** `11.0.29` (nota: `11.0.28` não foi lançado)
- **BOM Boot 4.2.0:** `tomcat.version=11.0.27` → **exposto**

Outros CVEs Mend reportados no mesmo `11.0.27` (corrigidos em `11.0.29` segundo [security-11.html](https://tomcat.apache.org/security-11.html)), entre outros: `CVE-2026-106012`, `CVE-2026-116600`, `CVE-2026-116830`, `CVE-2026-117517`, `CVE-2026-118028`, `CVE-2026-118233`, `CVE-2026-118436`, `CVE-2026-121649`.

### Por que não ficamos em Tomcat 11.0.29

`11.0.29` elimina a família acima, mas introduz/mantém **CVE-2026-133325** (cluster TLS-PSK / TLS 1.3; fix planejado em **11.0.30**, ainda não no Central). Scanners (Mend/Maven Repository) continuam marcando `tomcat-embed-core:11.0.29`.

Neste lab **não** usamos cluster Tomcat — o risco prático de `CVE-2026-133325` em embedded single-node é nulo — mas o painel Mend permaneceria vermelho. Decisão: **sair do Tomcat**.

### Remediação aplicada

1. Excluir `spring-boot-starter-tomcat` de `spring-boot-starter-web`
2. Adicionar `spring-boot-starter-jetty` (Jetty **12.1.15** via BOM)
3. Excluir `tomcat-embed-el` de Jetty e de `spring-boot-starter-validation` (API); EL via `org.glassfish.expressly:expressly:6.0.0`
4. `server.tomcat.*` → `server.jetty.max-http-form-post-size` em `portability-api` `application.yml`

## PostgreSQL JDBC

- **BOM:** `42.7.14` — faixa Snyk/pgJDBC `[,42.7.15)` (parser / escape / simple-mode, ex. CVE-2026-134841+)
- **Remediação:** `<postgresql.version>42.7.15</postgresql.version>` nos dois `pom.xml`

## android-json (somente teste)

- **CVE-2026-110974** — recursão sem limite de profundidade; artefato sem patch futuro
- **Caminho:** `spring-boot-starter-test` → `jsonassert` → `android-json`
- **Remediação:** exclusion + `org.json:json:20260814` (`test`)

## Objenesis (somente teste) — CVE-2026-116486

- **Fonte:** [Mend CVE-2026-116486](https://www.mend.io/vulnerability-database/CVE-2026-116486/)
- **CWE:** CWE-386 (confusão de tipo). O cache de `ObjenesisBase.getInstantiatorOf()` usa `clazz.getName()`. Duas classes com o mesmo nome em class loaders diferentes colidem, e `newInstance()` devolve o tipo errado.
- **Faixa:** `org.objenesis:objenesis` `>=1.0` e `<3.6`. Fix: **3.6**.
- **CVSS v3:** 4.5 (local, complexidade alta). Não está no classpath de produção.
- **Caminho:** `spring-boot-starter-test` → `mockito-core` 5.24.0, que declara `objenesis` **3.3** direto. O BOM do Boot 4.2.0 não tem propriedade `objenesis.version`.
- **Remediação:** `<objenesis.version>3.6</objenesis.version>` e `dependencyManagement` nos dois `pom.xml`. A exclusão de `android-json` no mesmo starter continua sendo o CVE-2026-110974, outro artefato.

## commons-codec (somente teste)

- **CVE-2026-119078** (e correlatos Mend) — Blake3 `doFinalize` / documentação KDF; fix documental em `1.23.0`
- **Caminho:** Testcontainers → commons-compress → commons-codec
- **Remediação:** `<commons-codec.version>1.23.0</commons-codec.version>`
- **Nota:** a aplicação não usa Blake3; bump limpa o scanner e alinha a transitiva de teste

## Dependabot (GitHub)

Ativado no repositório público para **alertas de vulnerabilidade** e **security updates** (PRs automáticos de CVE). Version updates semanais via [`.github/dependabot.yml`](../../.github/dependabot.yml).

| Camada | Ecosistema | Manifests |
| --- | --- | --- |
| Backend | `maven` | `apps/portability-api`, `apps/central-simulator` |
| Console | `npm` (pnpm lock) | `apps/web` |
| E2E | `npm` (pnpm lock) | `tests/e2e` |
| CI | `github-actions` | `.github/workflows` |

- **Alerts / security PRs:** Settings → Advanced Security (API: `vulnerability-alerts` + `automated-security-fixes`). Painel: [Dependabot alerts](https://github.com/mrdouglasmorais/Payroll-Portability-Platform---Case/security/dependabot).
- **Version updates:** exigem `dependabot.yml` na branch default (`main`) após merge.
- **CI complementar:** job `trivy` (fs CRITICAL/HIGH), CodeQL, Gitleaks — não substituem o grafo Dependabot.
- **IDE Mend:** continua útil para feedback local; alinhar remediações com este doc.

PRs de security updates são agrupados por ecossistema (`applies-to: security-updates`). Revisar Boot/Jetty/JDBC com o mesmo critério deste inventário (não aceitar bump cego que reintroduza Tomcat vulnerável).

## Limitações / follow-ups

- Quando sair **Spring Boot 4.2.x** (ou Tomcat **11.0.30**) alinhado ao BOM, reavaliar se Jetty continua sendo a escolha ou se voltar ao Tomcat default do Boot
- Version updates do Dependabot só agendam após o `dependabot.yml` estar em `main`
- Não declarar “zero CVE eternamente”: bases GitHub Advisory / Mend / NVD atualizam após o tip

## Como revalidar

O `./mvnw` da raiz força o pom do lab e ignora outro `-f`. Use o wrapper de cada app.

```bash
./apps/portability-api/mvnw -B -f apps/portability-api/pom.xml dependency:tree | rg -i 'tomcat|jetty-server|postgresql:|android-json|commons-codec|objenesis'
./apps/central-simulator/mvnw -B -f apps/central-simulator/pom.xml dependency:tree | rg -i 'tomcat|jetty-server|postgresql:|android-json|commons-codec|objenesis'
./apps/portability-api/mvnw -B -f apps/portability-api/pom.xml -Punit test
./apps/central-simulator/mvnw -B -f apps/central-simulator/pom.xml -Punit test
```

Esperado: **sem** `org.apache.tomcat.embed`; Jetty `12.1.15`; PostgreSQL `42.7.15`; codec `1.23.0`; sem `android-json`; Objenesis `3.6`.
