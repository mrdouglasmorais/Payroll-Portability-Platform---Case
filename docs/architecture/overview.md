# Visão geral da arquitetura

**Documento balizador:** [system-design.md](system-design.md) — abra o Miro pelo [frame 00 · Mapa de navegação](https://miro.com/app/board/uXjVEJ1cEDw=/?share_link_id=843643210573&moveToWidget=3458764691629361954).

Este overview é o resumo executável no repositório; decisões devem rastrear o Miro. Idioma: português (termos técnicos: C4, HMAC, etc.).

```mermaid
flowchart LR
  Operador --> Console[Console web]
  Console --> API[Portability API]
  API --> Postgres[(Postgres da plataforma)]
  Worker[Worker na API] --> Postgres
  Worker -->|HTTP assinado| Central[Central simulada]
  API -->|Consentimento e agenda assinados| Central
  Central --> PostgresCentral[(Postgres da Central)]
```

Módulos: consentimento, agenda, portabilidade, liquidação, auditoria; integração e shared são suporte. Empacotar por feature; domínio/aplicação/adaptadores só onde necessário. Sem acesso cruzado direto à persistência entre módulos. Liquidação pode permanecer dentro de portabilidade enquanto não houver ciclo de vida independente.

```mermaid
sequenceDiagram
  participant Console as Console web
  participant API as Portability API
  participant Postgres as Postgres da plataforma
  participant Worker as Worker
  participant Central as Central simulada
  Console->>API: POST com chave de idempotência
  API->>Postgres: Operação + reserva + evento + job (atômico)
  API-->>Console: 202 + operationId
  Worker->>Central: POST assinado com chave externa estável
  Central-->>Worker: 202 + protocolo
  Worker->>Central: GET status
  Central-->>Worker: PENDENTE ou terminal
  Worker->>Postgres: Confirma ou rejeita + auditoria
```

Breakpoints IntelliJ (`portability-api`, tags `SEQ_01`…`SEQ_11`): [ide/intellij/README.md](../../ide/intellij/README.md).

## Fronteiras

- A UI só fala com a API da plataforma.
- A Central é um processo e um banco separados.
- Autorização e agenda entram pela API da plataforma (HMAC para a Central).
- O worker envia e consulta portabilidades; a UI nunca chama a Central.

## Decisões que exigem ADR

- Bancos separados para plataforma e Central.
- Jobs persistentes no PostgreSQL (sem broker no lab).
- Polling do status na Central (sem webhook no contrato do desafio).
- Conta efetiva só muda após confirmação verificada.
