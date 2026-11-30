#!/usr/bin/env bash
# Domain mutation (PITest) against unit tests only — no Spring/Testcontainers ITs.
# Report: apps/<module>/target/pit-reports/index.html
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODULE="${1:-portability-api}"
cd "${ROOT}/apps/${MODULE}"

find target -maxdepth 1 -name 'pit-reports*' -exec rm -rf {} + 2>/dev/null || true

echo "==> mutation (PITest domain, unit drivers): ${MODULE}"
./mvnw -B -Pmutation clean test org.pitest:pitest-maven:mutationCoverage

REPORT="$(pwd)/target/pit-reports/index.html"
echo "==> PITest HTML: ${REPORT}"

SUMMARY="$(find target -name mutations.xml | head -n 1 || true)"
if [[ -n "${SUMMARY}" ]]; then
  python3 - "${SUMMARY}" <<'PY'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
killed = survived = nocov = total = 0
for m in root.iter("mutation"):
    total += 1
    status = (m.get("status") or "").upper()
    if status == "KILLED":
        killed += 1
    elif status == "SURVIVED":
        survived += 1
    elif status == "NO_COVERAGE":
        nocov += 1
den = killed + survived
pct = (killed / den * 100) if den else 0.0
score = (killed / total * 100) if total else 0.0
print(f"Report XML: {sys.argv[1]}")
print(f"Mutations: total={total} killed={killed} survived={survived} no_coverage={nocov}")
print(f"Mutation coverage (killed/total): {score:.1f}%")
print(f"Test strength (killed/(killed+survived)): {pct:.1f}%")
PY
fi
