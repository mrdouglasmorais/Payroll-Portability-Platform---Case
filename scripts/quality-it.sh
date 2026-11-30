#!/usr/bin/env bash
# Integration tests only (*IT.java) — requires Docker (Testcontainers).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="${1:-portability-api}"
cd "${ROOT}/apps/${MODULE}"
echo "==> integration tests: ${MODULE}"
# skipTests = Surefire only; Failsafe still runs via verify
./mvnw -B -DskipTests verify
echo "==> failsafe report: $(pwd)/target/failsafe-reports"
