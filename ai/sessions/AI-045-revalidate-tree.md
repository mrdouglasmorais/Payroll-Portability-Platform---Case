# AI-045 — Comando de revalidação da árvore

**Date:** 2026-11-30  
**Author:** Douglas Morais (via Cursor agent)  
**Skills:** documentation  

## Prompt (redacted)

Aplique os commits, abra a PR e conclua. O CodeRabbit tinha marcado o filtro só de Objenesis.

## Decision

O `dependency:tree` de cada app volta a listar Tomcat, Jetty, PostgreSQL, `android-json`, Commons Codec e Objenesis. O wrapper continua sendo o de cada módulo, porque o `./mvnw` da raiz ignora outro `-f`.

## Validation

```text
portability-api e central-simulator, mesmo recorte:
  jetty-server 12.1.15
  org.postgresql:postgresql 42.7.15
  commons-codec 1.23.0
  objenesis 3.6
  sem tomcat e sem android-json
```

## Remaining risks

- O piso de mutação do simulador segue fora do CI
