# AI-025 — Postman collections + interview persona seeds

**Date:** 2026-11-27  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** api-contract-design, documentation, privacy-engineering, ai-governance  

## Prompt (redacted)

Analisar o projeto; criar diretório Postman para preparação de exame; expandir seeds com personas reais da entrevista (Douglas, Thalisson, Larissa, Juliana).

## Constraints

- IDs de beneficiário permanecem sintéticos (`ben-douglas` …).
- E-mails/nomes só como rótulos de lab (docs/Postman); Central não tem coluna de e-mail.
- Não reabrir parcelas `PORTED`; V12 = INSERT ON CONFLICT DO NOTHING.
- Não inventar resultados de teste.

## Changes / files

- `apps/central-simulator/.../V12__interview_persona_seeds.sql`
- `scripts/lab-seed-interview-personas.sh`
- `postman/` — collection + environment + README
- `docs/architecture/seed-inventory.md`, `README.md`

## Suggestions rejected and why

- Coluna `email` / `display_name` na Central: fora do contrato; platform já usa `external_ref` como display no authorize.
- Trocar default da UI de `ben-ui` → `ben-douglas`: quebraria Playwright; personas ficam no Postman.

## Commands and actual outputs

```text
$ chmod +x scripts/lab-seed-interview-personas.sh
$ python3 -m json.tool postman/Payroll-Portability-Platform.postman_collection.json > /dev/null
$ python3 -m json.tool postman/Local-Lab.postman_environment.json > /dev/null
```

## Validation

JSON Postman: parse OK. Flyway V12 / script seed contra Compose: NOT_RUN (lab depende do ambiente local do candidato).

## Human review / decision

pending

## Remaining risks

- Volume lab sem migrate V12 precisa do script ou `compose down -v`.
- Contatos reais no repo: consciente para exame; não usar em demos públicas além do lab.
