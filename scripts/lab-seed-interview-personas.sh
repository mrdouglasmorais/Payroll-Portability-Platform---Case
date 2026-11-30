#!/usr/bin/env bash
# Laboratory helper — ensure interview persona OPEN parcels exist on Central.
#
# Safe for volumes that already ran migrations before V12, or after parcels were PORTED:
# inserts NEW external_installment_id rows only (never reopens PORTED).
# Prefer docker compose down -v for a full clean lab.
# Personas use Star Wars aliases (no real interviewer names).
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
    ('11111111-1111-1111-1111-111111111601', 'parcela-luke-1', 'ben-luke', 'conv-1', 210.00, DATE '2027-04-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111602', 'parcela-luke-2', 'ben-luke', 'conv-1', 220.50, DATE '2027-05-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111603', 'parcela-luke-3', 'ben-luke', 'conv-1', 230.00, DATE '2027-06-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111611', 'parcela-han-1', 'ben-han', 'conv-1', 315.00, DATE '2027-04-10', 'OPEN'),
    ('11111111-1111-1111-1111-111111111612', 'parcela-han-2', 'ben-han', 'conv-1', 325.00, DATE '2027-05-10', 'OPEN'),
    ('11111111-1111-1111-1111-111111111621', 'parcela-leia-1', 'ben-leia', 'conv-1', 180.00, DATE '2027-04-15', 'OPEN'),
    ('11111111-1111-1111-1111-111111111622', 'parcela-leia-2', 'ben-leia', 'conv-1', 190.00, DATE '2027-05-15', 'OPEN'),
    ('11111111-1111-1111-1111-111111111631', 'parcela-rey-1', 'ben-rey', 'conv-1', 275.00, DATE '2027-04-20', 'OPEN'),
    ('11111111-1111-1111-1111-111111111632', 'parcela-rey-2', 'ben-rey', 'conv-1', 285.75, DATE '2027-05-20', 'OPEN'),
    ('11111111-1111-1111-1111-111111111641', 'parcela-luke-reject-1', 'ben-luke-reject', 'conv-1', 99.00, DATE '2027-04-05', 'OPEN'),
    ('11111111-1111-1111-1111-111111111642', 'parcela-leia-503-1', 'ben-leia-503', 'conv-1', 88.00, DATE '2027-04-06', 'OPEN'),
    ('11111111-1111-1111-1111-111111111643', 'parcela-han-timeout-1', 'ben-han-timeout', 'conv-1', 77.00, DATE '2027-04-07', 'OPEN')
ON CONFLICT DO NOTHING;

-- Extra OPEN rows when canonical ones were already PORTED (never reopen).
INSERT INTO agenda_installments (
    id, external_installment_id, beneficiary_id, agreement_id, amount, discount_date, status
) VALUES
    (gen_random_uuid(), 'parcela-luke-extra-${SUFFIX}-a', 'ben-luke', 'conv-1', 240.00, DATE '2027-07-01', 'OPEN'),
    (gen_random_uuid(), 'parcela-luke-extra-${SUFFIX}-b', 'ben-luke', 'conv-1', 245.00, DATE '2027-08-01', 'OPEN'),
    (gen_random_uuid(), 'parcela-han-extra-${SUFFIX}', 'ben-han', 'conv-1', 330.00, DATE '2027-07-10', 'OPEN'),
    (gen_random_uuid(), 'parcela-leia-extra-${SUFFIX}', 'ben-leia', 'conv-1', 195.00, DATE '2027-07-15', 'OPEN'),
    (gen_random_uuid(), 'parcela-rey-extra-${SUFFIX}', 'ben-rey', 'conv-1', 290.00, DATE '2027-07-20', 'OPEN')
ON CONFLICT (external_installment_id) DO NOTHING;
SQL

echo "LAB_INTERVIEW_SEED_OK suffix=${SUFFIX}"
echo "Authorize each persona via Platform API / console (conv-1) before agenda sync."
echo "IDs: ben-luke | ben-han | ben-leia | ben-rey"
echo "Faults: ben-luke-reject | ben-leia-503 | ben-han-timeout"
