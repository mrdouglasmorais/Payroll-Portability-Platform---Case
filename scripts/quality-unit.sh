#!/usr/bin/env bash
# Fast unit tests only (*Test.java) — no Docker / Failsafe ITs.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="${1:-portability-api}"
cd "${ROOT}/apps/${MODULE}"
echo "==> unit tests: ${MODULE}"
./mvnw -B -Punit test
echo "==> surefire report: ${PWD}/target/surefire-reports"
