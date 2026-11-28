-- Interview / exam lab personas (synthetic beneficiary IDs).
-- Display names and contact labels live in docs + Postman — Central only keys by beneficiary_id.
-- UUID range 16xx (do NOT reuse 15xx — reserved by V6 recovery parcels 1501/1502).
-- Do not rewrite V2–V11. Fresh lab or next migrate applies these OPEN parcels.

INSERT INTO agenda_installments (
    id, external_installment_id, beneficiary_id, agreement_id, amount, discount_date, status
) VALUES
    -- Douglas Morais
    ('11111111-1111-1111-1111-111111111601', 'parcela-douglas-1', 'ben-douglas', 'conv-1', 210.00, DATE '2027-04-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111602', 'parcela-douglas-2', 'ben-douglas', 'conv-1', 220.50, DATE '2027-05-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111603', 'parcela-douglas-3', 'ben-douglas', 'conv-1', 230.00, DATE '2027-06-01', 'OPEN'),
    -- Thalisson Estrela Lopes
    ('11111111-1111-1111-1111-111111111611', 'parcela-thalisson-1', 'ben-thalisson', 'conv-1', 315.00, DATE '2027-04-10', 'OPEN'),
    ('11111111-1111-1111-1111-111111111612', 'parcela-thalisson-2', 'ben-thalisson', 'conv-1', 325.00, DATE '2027-05-10', 'OPEN'),
    -- Larissa Carpinetti Goncalves
    ('11111111-1111-1111-1111-111111111621', 'parcela-larissa-1', 'ben-larissa', 'conv-1', 180.00, DATE '2027-04-15', 'OPEN'),
    ('11111111-1111-1111-1111-111111111622', 'parcela-larissa-2', 'ben-larissa', 'conv-1', 190.00, DATE '2027-05-15', 'OPEN'),
    -- Juliana Freitas
    ('11111111-1111-1111-1111-111111111631', 'parcela-juliana-1', 'ben-juliana', 'conv-1', 275.00, DATE '2027-04-20', 'OPEN'),
    ('11111111-1111-1111-1111-111111111632', 'parcela-juliana-2', 'ben-juliana', 'conv-1', 285.75, DATE '2027-05-20', 'OPEN'),
    -- Deterministic fault twins (same naming rule as ben-001-reject / ben-001-503)
    ('11111111-1111-1111-1111-111111111641', 'parcela-douglas-reject-1', 'ben-douglas-reject', 'conv-1', 99.00, DATE '2027-04-05', 'OPEN'),
    ('11111111-1111-1111-1111-111111111642', 'parcela-larissa-503-1', 'ben-larissa-503', 'conv-1', 88.00, DATE '2027-04-06', 'OPEN'),
    ('11111111-1111-1111-1111-111111111643', 'parcela-thalisson-timeout-1', 'ben-thalisson-timeout', 'conv-1', 77.00, DATE '2027-04-07', 'OPEN')
ON CONFLICT DO NOTHING;
