-- Interview / exam lab personas (synthetic beneficiary IDs).
-- Display names are Star Wars aliases in docs + Postman — never real interviewer names.
-- Central only keys by beneficiary_id.
-- UUID range 16xx (do NOT reuse 15xx — reserved by V6 recovery parcels 1501/1502).
-- Do not rewrite V2–V11. Fresh lab or wipe+migrate applies these OPEN parcels.
-- If an old volume still has ben-douglas/ben-larissa/… rows: ./mvnw -Plab-wipe && compose up.

INSERT INTO agenda_installments (
    id, external_installment_id, beneficiary_id, agreement_id, amount, discount_date, status
) VALUES
    -- Luke Skywalker
    ('11111111-1111-1111-1111-111111111601', 'parcela-luke-1', 'ben-luke', 'conv-1', 210.00, DATE '2027-04-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111602', 'parcela-luke-2', 'ben-luke', 'conv-1', 220.50, DATE '2027-05-01', 'OPEN'),
    ('11111111-1111-1111-1111-111111111603', 'parcela-luke-3', 'ben-luke', 'conv-1', 230.00, DATE '2027-06-01', 'OPEN'),
    -- Han Solo
    ('11111111-1111-1111-1111-111111111611', 'parcela-han-1', 'ben-han', 'conv-1', 315.00, DATE '2027-04-10', 'OPEN'),
    ('11111111-1111-1111-1111-111111111612', 'parcela-han-2', 'ben-han', 'conv-1', 325.00, DATE '2027-05-10', 'OPEN'),
    -- Leia Organa
    ('11111111-1111-1111-1111-111111111621', 'parcela-leia-1', 'ben-leia', 'conv-1', 180.00, DATE '2027-04-15', 'OPEN'),
    ('11111111-1111-1111-1111-111111111622', 'parcela-leia-2', 'ben-leia', 'conv-1', 190.00, DATE '2027-05-15', 'OPEN'),
    -- Rey
    ('11111111-1111-1111-1111-111111111631', 'parcela-rey-1', 'ben-rey', 'conv-1', 275.00, DATE '2027-04-20', 'OPEN'),
    ('11111111-1111-1111-1111-111111111632', 'parcela-rey-2', 'ben-rey', 'conv-1', 285.75, DATE '2027-05-20', 'OPEN'),
    -- Deterministic fault twins (same naming rule as ben-001-reject / ben-001-503)
    ('11111111-1111-1111-1111-111111111641', 'parcela-luke-reject-1', 'ben-luke-reject', 'conv-1', 99.00, DATE '2027-04-05', 'OPEN'),
    ('11111111-1111-1111-1111-111111111642', 'parcela-leia-503-1', 'ben-leia-503', 'conv-1', 88.00, DATE '2027-04-06', 'OPEN'),
    ('11111111-1111-1111-1111-111111111643', 'parcela-han-timeout-1', 'ben-han-timeout', 'conv-1', 77.00, DATE '2027-04-07', 'OPEN')
ON CONFLICT DO NOTHING;
