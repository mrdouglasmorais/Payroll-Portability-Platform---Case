#!/usr/bin/env bash
# Laboratory helper — OPEN parcels for M6 reject path (ben-001-reject).
#
# Inserts parcela-reject-load-01..N only (never reopens PORTED).
# Canonical parcela-reject-1 remains from Flyway V3.
# Prefer docker compose down -v for a full clean lab.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if ! docker compose ps --status running --services 2>/dev/null | grep -qx central-db; then
  echo "ERROR: central-db is not running" >&2
  exit 1
fi

COUNT="${1:-20}"
if ! [[ "${COUNT}" =~ ^[0-9]+$ ]] || [[ "${COUNT}" -lt 1 ]] || [[ "${COUNT}" -gt 100 ]]; then
  echo "ERROR: count must be 1..100 (got: ${COUNT})" >&2
  exit 1
fi

echo "Seeding ${COUNT} OPEN parcela-reject-load-* for ben-001-reject/conv-1"

VALUES=""
for i in $(seq 1 "${COUNT}"); do
  PAD=$(printf '%02d' "${i}")
  EXT="parcela-reject-load-${PAD}"
  AMOUNT=$(awk -v n="${i}" 'BEGIN { printf "%.2f", 100 + n }')
  DAY=$((10 + (i % 18)))
  if [[ -n "${VALUES}" ]]; then
    VALUES+=","
  fi
  VALUES+="
  (gen_random_uuid(), '${EXT}', 'ben-001-reject', 'conv-1', ${AMOUNT}, DATE '2027-06-${DAY}', 'OPEN')"
done

docker compose exec -T central-db psql -U central -d central <<SQL
INSERT INTO agenda_installments (
  id, external_installment_id, beneficiary_id, agreement_id, amount, discount_date, status
) VALUES ${VALUES}
ON CONFLICT (external_installment_id) DO NOTHING;

INSERT INTO authorizations (id, beneficiary_id, agreement_id, authorization_id, status, created_at)
VALUES (gen_random_uuid(), 'ben-001-reject', 'conv-1', 'auth-lab-reject-load', 'ACCEPTED', now())
ON CONFLICT (beneficiary_id, agreement_id)
DO UPDATE SET status = 'ACCEPTED';
SQL

echo "LAB_REJECT_LOAD_SEED_OK count=${COUNT} beneficiary=ben-001-reject"
echo "Authorize via Platform API (ben-001-reject / conv-1) before agenda sync if needed."
