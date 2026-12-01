# Harness de IA

Catálogo de skills: `.agents/skills/` (33). Instruções do projeto: `AGENTS.md`. Skills são procedimentos, não agentes autônomos.

Use `sessions/TEMPLATE.md` para evidência. Sessões em `sessions/` (`AI-000` …).

## Defesa no code review (exemplos concretos)

A IA acelera implementação; a revisão humana fecha invariantes financeiras. Exemplos em que sugestões foram **rejeitadas ou corrigidas**:

1. **Reabrir parcelas PORTED via migration/script “de reset”** — rejeitado. V8 ficou histórica; script de lab passou a **recusar** reopen; reset = volumes descartáveis.
2. **Kill de processo vendido como cobertura da janela crítica** — corrigido na narrativa. O harness cobre SIGKILL **depois** de persistir o protocolo; a janela Central-aceite → persistência local permanece residual mitigado por idempotência.
3. **Contadores financeiros dentro da transação** — corrigido com `afterCommit` (rollback não pode inflar métrica).
4. **Disputa de parcela retornando 500/400** — falha que passou por geração assistida e por testes que só contavam “exception” sem assert HTTP. Corrigido com `reserveIfOpen` + mapeamento **409**, e teste MockMvc concorrente (duas chaves, mesma parcela).
5. **Co-authored-by: Cursor no commit** — preferência do tip: só identidade do candidato. O trailer ainda pode aparecer quando a ferramenta de commit do cloud agent o anexa automaticamente; isso não é prova de coautoria humana revisada.

Não trate narrativa de sessão como prova sem comando executado. Humanos aprovam commits e mudanças de invariante financeira.

## Tabela de resultados (sugestões)

| Resultado | Exemplo | Onde |
| --- | --- | --- |
| **Aceita** | Feature packages + JDBC sem ORM; jobs com lease no Postgres; HMAC em headers | ADRs 002/003/006/009 |
| **Aceita** | Separar status de negócio vs técnico (`REQUIRES_REVIEW` derivado de `EXHAUSTED`) | ADR-007 |
| **Corrigida** | Kill de processo como cobertura da janela crítica → narrativa ajustada (pós-persistência) | README / AI-014 |
| **Corrigida** | Contadores financeiros na TX → `afterCommit` | telemetria |
| **Corrigida** | Disputa de parcela → 409 + `reserveIfOpen` (não 500) | CreatePortabilityService |
| **Rejeitada** | Reabrir `PORTED` via migration/script de reset | V8 histórica; lab-wipe |
| **Preferência** | tip só do candidato (sem `Co-authored-by: Cursor`) | cloud agent ainda pode anexar o trailer automaticamente |
| **Rejeitada** | i18n multi-idioma completo (i18next) no console | AI-011 — pt-BR único |

## Sessões registradas

| ID | Tema |
|---|---|
| AI-000 | Fundação |
| AI-001 | Bootstrap |
| AI-002 | Domínio / persistência |
| AI-003 | Central |
| AI-004 | Núcleo de portabilidade |
| AI-005 | Console web |
| AI-005b | System design / Miro |
| AI-006 | Qualidade |
| AI-007 | Recuperação de falhas |
| AI-008 | Integridade financeira |
| AI-009 | Correção financeira |
| AI-010 | Endurecimento residual |
| AI-011 | UI pt-BR |
| AI-012 | Prontidão de release |
| AI-013 | Observabilidade + validação manual |
| AI-014 | Hardening final de release |
| AI-015…020 | Observabilidade, load, validação |
| AI-021 | README bibliotecas |
| AI-022 | RF4/RF5 conta + histórico |
| AI-023 | Paginação do histórico |
| AI-024 | Alinhamento docs vs código (matriz/ADRs) |
| AI-025 | Postman + seeds personas entrevista |
| AI-046 | Backlog pendências review (#15) |
| AI-047 | Regressões HMAC + corte |
| AI-048 | Corte só na 1ª SUBMIT |
| AI-049 | Tip evidence + comece-aqui |
| AI-050 | Higiene hexagonal / worker / revoke |
| AI-051 | Tip evidence pós-#17 + fechamento AI-050 |

Nunca publique segredos ou dados reais de beneficiários.
