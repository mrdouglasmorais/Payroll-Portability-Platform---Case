# AI-033 — Mend dependency hardening (Tomcat → Jetty)

**Date:** 2026-11-28  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** application-security, documentation, ai-governance, java-engineering, spring-boot-engineering  

## Prompt (redacted)

IDE/Mend apontou transitivas vulneráveis em `apps/portability-api/pom.xml` (Tomcat embed, android-json, commons-codec; depois PostgreSQL JDBC). Pedido para analisar, corrigir, **documentar** e **commitar sem assinar** (GPG). Referência: [CVE-2026-116561 (Mend)](https://www.mend.io/vulnerability-database/CVE-2026-116561/).

## Constraints

- Sem inventar resultados de teste
- Commit sem assinatura GPG (`--no-gpg-sign`) a pedido explícito
- Não enfraquecer invariantes financeiras

## Changes / files

- `apps/portability-api/pom.xml` / `apps/central-simulator/pom.xml` — Jetty + Expressly; overrides postgresql/codec; exclusion android-json + org.json teste
- `apps/portability-api/src/main/resources/application.yml` — `server.jetty.max-http-form-post-size`
- `docs/security/dependency-vulnerabilities.md` — inventário CVE + remediação
- `README.md` — Jetty na matriz de libs + link ao doc de segurança
- `ai/sessions/AI-033-mend-dependency-hardening.md` — esta evidência

## Suggestions rejected and why

- Ficar em Tomcat `11.0.29`: elimina CVE-2026-116561 etc., mas Mend/MavenRepo ainda marcam **CVE-2026-133325** até `11.0.30` (não publicado)
- Snapshots/nightly Tomcat `11.0.30-dev`: fora de Central estável para o lab

## Commands and actual outputs

```text
$ ./mvnw -B -f apps/portability-api/pom.xml dependency:tree | rg -i tomcat
NO TOMCAT

$ ./mvnw -B -f apps/portability-api/pom.xml -Punit test
Tests run: 58, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS

$ ./mvnw -B -f apps/central-simulator/pom.xml -Punit test
BUILD SUCCESS
```

## Validation

PASS (unit ambos apps; árvore sem Tomcat embed). NOT_RUN neste tip: IT/Failsafe, compose rebuild, CI remota.

## Human review / decision

Commits sem GPG a pedido do humano. Aprovação humana para merge/push.

## Remaining risks

- Boot 4.2.1+ / Tomcat 11.0.30 podem mudar a decisão Jetty vs Tomcat default
- Novos CVEs Mend após o tip não cobertos por este inventário
