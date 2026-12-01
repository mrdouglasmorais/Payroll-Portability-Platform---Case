# Comece aqui (avaliador)

Uma página para orientar a leitura. O resto da documentação é referência.

## O que é isto

Laboratório de **portabilidade de descontos em folha**: plataforma (API + worker + console) fala com uma **Central de Convênios simulada** via HTTP assinado (HMAC). Dados sintéticos apenas.

## Subir em 2 minutos

```bash
cp .env.example .env
docker compose up --build -d
```

| O quê | URL |
| --- | --- |
| Console | http://localhost:5173 |
| API | http://localhost:8080/actuator/health |
| Central | http://localhost:8081/actuator/health |

Demo: `ben-ui` / `conv-1` → autorize → parcela → envie → **Confirmada**.

Detalhes e sem Docker: [README](../README.md).

## Onde olhar o desenho (nessa ordem)

1. [Miro — mapa 00](https://miro.com/app/board/uXjVEJ1cEDw=/?share_link_id=843643210573&moveToWidget=3458764691629361954) — decisões de system design  
2. [overview](architecture/overview.md) — C4 executável no repo  
3. ADRs-chave: [estado vs falha](adr/ADR-007-state-machine.md) · [HMAC](adr/ADR-009-hmac.md) · [jobs](adr/ADR-006-persistent-jobs.md) · [idempotência](adr/ADR-005-idempotency.md)  
4. Specs-chave: [portabilidade](specs/SPEC-003-portability.md) · [falhas](specs/SPEC-008-failure-recovery.md) · [integridade](specs/SPEC-006-integrity.md)  
5. [compliance-matrix](compliance-matrix.md) — RF/RNF ↔ evidência  

## Invariantes que o case testa

- Falha técnica (**HMAC 401**, 503, timeout) **não** vira `REJEITADA`  
- Rejeição de negócio na SUBMIT: só **403** (convênio) / **409** (parcela)  
- Conta efetiva só muda em `CONFIRMADA`; rejeição preserva a anterior  
- Corte D-x no create e na **1ª** SUBMIT; após aceite da Central, Central é SoT  
- Auditoria `operation_events` append-only  
- Consentimento aceito pode ser **revogado** localmente (`POST /api/v1/autorizacoes/revogar`)  

## Como provar

| Gate | Onde |
| --- | --- |
| Tip `main` + CI | [README — Evidência do tip](../README.md#evidência-do-tip-publicado) |
| Aceite / matriz | [acceptance.md](acceptance.md) · [compliance-matrix.md](compliance-matrix.md) |
| Harness de IA | [ai/README.md](../ai/README.md) · sessões em `ai/sessions/` |
| Trade-offs | [README — Trade-offs](../README.md#trade-offs-considerados) |

## O que *não* ler primeiro

ADRs longos além dos quatro acima, runbooks de IntelliJ/k6, inventário de seeds, sessões AI antigas — só se a pergunta do avaliador apontar para elas.
