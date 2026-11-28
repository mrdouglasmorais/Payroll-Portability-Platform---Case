# Inventário canônico de seeds (Central)

**Author:** Douglas Morais  
**Policy:** documentação apenas — **não** há migration/script de “clean seed” disponível para operadores. Flyway `V11` é marcador no-op (mesmo padrão de `V9`). Não reescreva seeds históricos (`V2`–`V10`).

Se um volume lab antigo aplicou uma versão anterior de `V11` (com DELETE) e o Flyway acusar checksum mismatch: `docker compose down -v` (lab descartável) e suba de novo.

## Inventário usado por demos / E2E / k6

| Beneficiário | Parcelas | Uso |
| --- | --- | --- |
| `ben-ui` / `conv-1` | `parcela-ui-1..4` | Console / Playwright |
| `ben-001` / `conv-1` | `parcela-seed-1..2`, `parcela-load-01..20` | E2E dual-stack / k6 confirm |
| `ben-001-reject` / `conv-1` | `parcela-reject-1`, `parcela-reject-load-01..N` | E2E reject / k6 M6 reject path |
| `ben-recover` / `conv-1` | `parcela-recover-1..2` | Recuperação / restart |
| Sufixos `*-reject`, `*-503`, `*-timeout` | parcelas de falha + sufixo | Falhas determinísticas |

`parcela-reject-load-*`: lab only via `./mvnw -Plab-seed-load-reject` (`scripts/lab-seed-load-reject-parcels.sh`) — INSERT OPEN, never reopens PORTED.

## Personas de entrevista / exame (V12)

IDs sintéticos estáveis; nomes/e-mails são **rótulos de lab** para a apresentação (não há coluna de e-mail na Central). Collection: [`postman/`](../../postman/README.md).

| Persona | `beneficiary_id` | Contato (rótulo) | Parcelas |
| --- | --- | --- | --- |
| Douglas Morais | `ben-douglas` | mr.douglasmorais23@gmail.com | `parcela-douglas-1..3` |
| Thalisson Estrela Lopes | `ben-thalisson` | thalissone@cielo.com.br | `parcela-thalisson-1..2` |
| Larissa Carpinetti Goncalves | `ben-larissa` | larissa.goncalves@cielo.com.br | `parcela-larissa-1..2` |
| Juliana Freitas | `ben-juliana` | juliana.freitas@byintera.com | `parcela-juliana-1..2` |
| Rejeição demo | `ben-douglas-reject` | — | `parcela-douglas-reject-1` |
| 503 demo | `ben-larissa-503` | — | `parcela-larissa-503-1` |
| Timeout demo | `ben-thalisson-timeout` | — | `parcela-thalisson-timeout-1` |

Migration: `V12__interview_persona_seeds.sql` (UUIDs `16xx` — **não** reutilizar `15xx`, reservado ao `V6` recover). Volume antigo: `./scripts/lab-seed-interview-personas.sh` (só INSERT OPEN; nunca reabre `PORTED`).

## Legacy no histórico Flyway (não usar em demos)

`V2` ainda insere `parcela-seed-3` / `ben-002`. Não fazem parte do inventário canônico acima (nenhum demo/E2E/k6 referencia). **Não** rode DELETE ad-hoc em volumes persistentes; em lab descartável use `docker compose down -v`.

## Reset

- Preferir beneficiários exclusivos por corrida (`ben-ui`, `ben-recover`).
- Reset estrutural de demo: `./mvnw -Plab-reset` / `scripts/lab-reset-demo-parcels.sh` (explícito — hoje recusa reopen financeiro).
- Volumes: `./mvnw -Plab-wipe` ≡ `docker compose down -v` (lab apenas).

## Atalhos Maven

POM raiz (`packaging=pom`) só encapsula scripts de lab — builds dos apps continuam em `apps/*/mvnw`.

| Comando | Script / efeito |
| --- | --- |
| `./mvnw -Plab-help` | Ajuda (profile default) |
| `./mvnw -Plab-seed-interview` | `scripts/lab-seed-interview-personas.sh` |
| `./mvnw -Plab-seed-ui` | `scripts/lab-seed-extra-ui-parcels.sh` |
| `./mvnw -Plab-seed-load-reject` | `scripts/lab-seed-load-reject-parcels.sh` (`-Dlab.count=N`) |
| `./mvnw -Plab-sync-auth` | `scripts/lab-sync-central-authorizations.sh` |
| `./mvnw -Plab-reset` | Política de reset (sem reopen) |
| `./mvnw -Plab-wipe` | `docker compose down -v` |

`-Dlab.suffix=…` repassado aos seeds quando informado.

## Dual-DB (platform vs Central)

`authorizations` na Central **não** são seed Flyway — nascem em runtime via `POST /autorizacoes`.  
Se só o volume `central-db` for recriado, consents `ACCEPTED` no platform ficam órfãos → agenda **403**.

Heal (lab):

1. `POST /api/v1/autorizacoes` de novo (a API reafirma na Central mesmo com consent local), ou
2. `./mvnw -Plab-sync-auth` / `./scripts/lab-sync-central-authorizations.sh`, ou
3. `./mvnw -Plab-wipe && docker compose up --build -d`
