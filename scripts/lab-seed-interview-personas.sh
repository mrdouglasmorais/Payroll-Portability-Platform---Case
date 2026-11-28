#!/usr/bin/env bash
# Laboratory helper — ensure interview persona OPEN parcels exist on Central.
#
# Safe for volumes that already ran migrations before V12, or after parcels were PORTED:
# inserts NEW external_installment_id rows only (never reopens PORTED).
# Prefer docker compose down -v for a full clean lab.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if ! docker compose ps --status running --services 2>/dev/null | grep -qx central-db; then
  echo "ERROR: central-db is not running" >&2
  exit 1
fi

SUFFIX="${1:-$(date +%s)}"

echo "Seeding interview persona OPEN parcels (suffix=${SUFFIX}) + canonical V12 ids if missing"
docker compose exec -T central-db psql -U central -d central <<SQL
-- UUID range 16xx — 15xx is V6 recovery (parcela-recover-1/2).
INSERT INTO agenda_installments (
    id, external_installment_id, beneficiary_id, agreement_id, amount, discount_date, status
) VALUES
    ('11111111-1111-1111-1111-111111111601', 'parcela-douglas-1', 'ben-douglas', 'conv-1', 210.00, DATE '2027-04-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111602', 'parcela-douglas-2', 'ben-douglas', 'conv-1', 220.50, DATE '2027-05-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111603', 'parcela-douglas-3', 'ben-douglas', 'conv-1', 230.00, DATE '2027-06-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111611', 'parcela-thalisson-1', 'ben-thalisson', 'conv-1', 315.00, DATE '2027-04-10', 'OPEN'),
    ('11111111-1111-1111-1111-111111111612', 'parcela-thalisson-2', 'ben-thalisson', 'conv-1', 325.00, DATE '2027-05-10', 'OPEN'),
    ('11111111-1111-1111-1111-111111111621', 'parcela-larissa-1', 'ben-larissa', 'conv-1', 180.00, DATE '2027-04-15', 'OPEN'),
    ('11111111-1111-1111-1111-111111111622', 'parcela-larissa-2', 'ben-larissa', 'conv-1', 190.00, DATE '2027-05-15', 'OPEN'),
    ('11111111-1111-1111-1111-111111111631', 'parcela-juliana-1', 'ben-juliana', 'conv-1', 275.00, DATE '2027-04-20', 'OPEN'),
    ('11111111-1111-1111-1111-111111111632', 'parcela-juliana-2', 'ben-juliana', 'conv-1', 285.75, DATE '2027-05-20', 'OPEN'),
    ('11111111-1111-1111-1111-111111111641', 'parcela-douglas-reject-1', 'ben-douglas-reject', 'conv-1', 99.00, DATE '2027-04-05', 'OPEN'),
    ('11111111-1111-1111-1111-111111111642', 'parcela-larissa-503-1', 'ben-larissa-503', 'conv-1', 88.00, DATE '2027-04-06', 'OPEN'),
    ('11111111-1111-1111-1111-111111111643', 'parcela-thalisson-timeout-1', 'ben-thalisson-timeout', 'conv-1', 77.00, DATE '2027-04-07', 'OPEN')
ON CONFLICT DO NOTHING;

-- Extra OPEN rows when canonical ones were already PORTED (never reopen).
INSERT INTO agenda_installments (
    id, external_installment_id, beneficiary_id, agreement_id, amount, discount_date, status
) VALUES
    (gen_random_uuid(), 'parcela-douglas-extra-${SUFFIX}-a', 'ben-douglas', 'conv-1', 240.00, DATE '2027-07-01', 'OPEN'),
    (gen_random_uuid(), 'parcela-douglas-extra-${SUFFIX}-b', 'ben-douglas', 'conv-1', 245.00, DATE '2027-08-01', 'OPEN'),
    (gen_random_uuid(), 'parcela-thalisson-extra-${SUFFIX}', 'ben-thalisson', 'conv-1', 330.00, DATE '2027-07-10', 'OPEN'),
    (gen_random_uuid(), 'parcela-larissa-extra-${SUFFIX}', 'ben-larissa', 'conv-1', 195.00, DATE '2027-07-15', 'OPEN'),
    (gen_random_uuid(), 'parcela-juliana-extra-${SUFFIX}', 'ben-juliana', 'conv-1', 290.00, DATE '2027-07-20', 'OPEN')
ON CONFLICT (external_installment_id) DO NOTHING;
SQL

echo "LAB_INTERVIEW_SEED_OK suffix=${SUFFIX}"
echo "Authorize each persona via Platform API / console (conv-1) before agenda sync."
echo "IDs: ben-douglas | ben-thalisson | ben-larissa | ben-juliana"
echo "Faults: ben-douglas-reject | ben-larissa-503 | ben-thalisson-timeout"
