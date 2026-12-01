# AI-031 — Quality gates (pre-commit, Jacoco ≥80%, mutation)

- Task / spec / ADR: quality gates; ADR-013 testing; AGENTS.md verification evidence
- Tool and model: Cursor agent (Composer)
- Skills loaded: java-engineering, test-engineering, devsecops, ai-governance
- Actual prompt (redacted): implement pre-commits with code quality, coverage and mutation; ensure coverage above 80%
- Constraints: do not invent PASS; keep pre-commit fast; mutation not on every commit

## Changes

- Jacoco line coverage gate `0.80` on `apps/portability-api` and `apps/central-simulator` (`mvn verify`)
- Spotless (Google AOSP, `ratchetFrom origin/main`) on both Java modules
- PITest profile `-Pmutation` (domain packages; soft threshold 60%; explicit goal only)
- Git hooks: `.githooks/pre-commit` (Spotless/oxlint), `.githooks/pre-push` (verify+Jacoco); `scripts/install-git-hooks.sh`
- CI: spotless check, Jacoco artifact upload, mutation job on `main` / label `mutation`
- New unit tests closing coverage gaps (HMAC, SyncAgenda, HttpCentralGateway, ApiExceptionHandler, Consent, SecurityHeaders)
- Docs: `docs/dev/maven.md` quality gates section

## Validation (actual)

```text
$ cd apps/portability-api && ./mvnw -B clean verify
# BUILD SUCCESS — Tests run: 84
# Jacoco line coverage: 1451/1675 = 86.63% (≥ 80% check met)

$ cd apps/central-simulator && ./mvnw -B verify
# BUILD SUCCESS
# Jacoco line coverage: 344/416 = 82.69% (≥ 80% check met)

$ cd apps/portability-api && ./mvnw -B spotless:check
# BUILD SUCCESS (after spotless:apply on new tests)

$ ./scripts/install-git-hooks.sh
# Git hooksPath → .githooks
```

```text
$ ./mvnw -B -Pmutation clean test org.pitest:pitest-maven:mutationCoverage
# Generated 204 mutations Killed 187 (92%) — BUILD SUCCESS (≥60% threshold)
```

- Validation: PASS (coverage + verify + spotless + PITest 92%)
- Human review / decision: closed — sessão original; commit de criação `a209a5ecef7056a4f7471ad179928067269f3bac`
- Commit reference: `a209a5ecef7056a4f7471ad179928067269f3bac`
- Remaining risks: Spotless ratchet needs `origin/main` fetch-depth; pre-push verify needs Docker for Testcontainers
