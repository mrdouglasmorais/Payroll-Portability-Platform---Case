#!/usr/bin/env bash
# Full gate: unit + IT + Jacoco ≥80% (same as CI / pre-push).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="${1:-all}"

run_module() {
  local mod="$1"
  echo "==> clean verify: ${mod} (unit + IT + Jacoco ≥80%)"
  (cd "${ROOT}/apps/${mod}" && ./mvnw -B clean verify)
  local csv="${ROOT}/apps/${mod}/target/site/jacoco/jacoco.csv"
  if [[ -f "${csv}" ]]; then
    python3 - "${csv}" <<'PY'
import csv, sys
rows = list(csv.DictReader(open(sys.argv[1])))
m = sum(int(r["LINE_MISSED"]) for r in rows)
c = sum(int(r["LINE_COVERED"]) for r in rows)
print(f"Jacoco line coverage: {c}/{c+m} = {c/(c+m)*100:.2f}%")
print(f"Report: {sys.argv[1].replace('jacoco.csv', 'index.html')}")
PY
  fi
}

if [[ "${MODULE}" == "all" ]]; then
  run_module portability-api
  run_module central-simulator
else
  run_module "${MODULE}"
fi
