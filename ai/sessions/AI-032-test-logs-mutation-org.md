# AI-032 — Quiet test logs + unit/IT/mutation organization

- Task / spec / ADR: quality DX; ADR-013; follow-up to AI-031
- Tool and model: Cursor agent (Composer)
- Skills loaded: test-engineering, java-engineering, ai-governance
- Actual prompt (redacted): logs messy; need logs + organization of tests especially mutation
- Constraints: do not invent PASS; keep mutation fast (no Testcontainers)

## Changes

- Quiet plain test logs (`logback-test.xml` + `application.properties`): no ECS JSON; frameworks WARN; `%kvp` for structured assertions
- Split tests: `*Test` → Surefire (unit), `*IT` → Failsafe (Spring/Testcontainers); renamed 8 classes
- Jacoco report/check on `verify` after Failsafe (combined coverage)
- PITest `-Pmutation`: unit drivers only, ~15s, threshold 55%, fixed `pit-reports` dir
- Scripts: `quality-unit.sh`, `quality-it.sh`, `quality-verify.sh`, `quality-mutation.sh`
- Docs: `docs/dev/maven.md` + SPEC/acceptance name updates

## Validation (actual)

```text
$ ./scripts/quality-unit.sh portability-api
# BUILD SUCCESS — Tests run: 58 — ecs JSON lines: 0

$ ./scripts/quality-verify.sh portability-api
# BUILD SUCCESS — Failsafe 26 ITs — Jacoco 86.63%

$ ./scripts/quality-verify.sh central-simulator
# BUILD SUCCESS — Jacoco 82.69%

$ ./scripts/quality-mutation.sh portability-api
# BUILD SUCCESS — 144 mutations, killed 80 (55.6%), test strength 77.7%, ~15s
# HTML: apps/portability-api/target/pit-reports/index.html
```

- Validation: PASS
- Human review / decision: closed — sessão original; commit de criação `fc5f78b0f4db14785bf88fb2d7fb9cb67c5dd9cd`
- Commit reference: `fc5f78b0f4db14785bf88fb2d7fb9cb67c5dd9cd`
- Remaining risks: mutation floor soft at 55% until more domain unit tests; macOS may still clone `target/* 2` dirs if IDE touches reports
