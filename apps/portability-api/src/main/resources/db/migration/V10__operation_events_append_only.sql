-- Append-only audit trail: reject UPDATE/DELETE on operation_events (ADR-008).
-- Next free platform version after V1–V4 (V5–V9 unused in this service).

CREATE OR REPLACE FUNCTION reject_operation_events_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'operation_events is append-only: % not allowed', TG_OP
        USING ERRCODE = 'integrity_constraint_violation';
END;
$$;

CREATE TRIGGER trg_operation_events_no_update
    BEFORE UPDATE ON operation_events
    FOR EACH ROW
    EXECUTE FUNCTION reject_operation_events_mutation();

CREATE TRIGGER trg_operation_events_no_delete
    BEFORE DELETE ON operation_events
    FOR EACH ROW
    EXECUTE FUNCTION reject_operation_events_mutation();
