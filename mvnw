#!/usr/bin/env bash
# Thin lab wrapper — reuses apps/portability-api Maven Wrapper against the root pom.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
exec "$ROOT/apps/portability-api/mvnw" -f "$ROOT/pom.xml" "$@"
