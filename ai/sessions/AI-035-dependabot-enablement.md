# AI-035 — Enable Dependabot for library vulnerability scanning

**Date:** 2026-11-29  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** devsecops, documentation, application-security  

## Prompt (redacted)

Analisar o projeto e ligar o Dependabot nas libs buscando vulnerabilidades.

## Decision

| Item | Ação |
| --- | --- |
| GitHub vulnerability alerts | `PUT .../vulnerability-alerts` → 204 |
| Dependabot security updates | `PUT .../automated-security-fixes` → enabled |
| Version updates | `.github/dependabot.yml` — maven (2 apps), npm (`apps/web`, `tests/e2e`), github-actions |
| Root `pom.xml` | Fora do Dependabot (fachada lab, sem BOM de app) |
| Docs | `docs/security/dependency-vulnerabilities.md` + menção no README |

Security PRs agrupados por ecossistema; version updates semanais (segunda, America/Sao_Paulo).

## Changes / files

- `.github/dependabot.yml`
- `docs/security/dependency-vulnerabilities.md`
- `README.md`
- `ai/sessions/AI-035-dependabot-enablement.md`

## Validation

```text
PUT vulnerability-alerts → HTTP 204
PUT automated-security-fixes → enabled=true
GET dependabot/alerts → 0 (grafo ainda indexando / sem alertas abertos no momento)
```

Version updates: ativos após merge de `dependabot.yml` em `main`.

## Remaining risks

- Alertas Maven transitivos dependem do dependency graph (pode levar minutos após enable)
- pnpm lock multi-doc (pnpm 12+) pode limitar alerts em alguns casos — version updates continuam
- Bumps de Spring Boot podem reintroduzir Tomcat; revisar PRs contra inventário Mend/Jetty
