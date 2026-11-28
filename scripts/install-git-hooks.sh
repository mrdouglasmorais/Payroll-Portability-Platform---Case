#!/usr/bin/env bash
# Point this clone at repo-managed hooks under .githooks/
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "${ROOT}"
git config core.hooksPath .githooks
chmod +x .githooks/pre-commit .githooks/pre-push
echo "Git hooksPath → .githooks (pre-commit format, pre-push verify+coverage)"
echo "Disable once: SKIP_QUALITY_HOOKS=1 git push"
