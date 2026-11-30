-- UNAVAILABLE: local OPEN installment no longer returned by Central for authorized agreements.
-- REVOKED: consent may be revoked after opt-in (channel/evidence still a documented limitation).

ALTER TABLE installment_snapshots
    DROP CONSTRAINT installment_status_chk;

ALTER TABLE installment_snapshots
    ADD CONSTRAINT installment_status_chk CHECK (
        status IN ('OPEN', 'RESERVED', 'PORTED', 'CLOSED', 'UNAVAILABLE')
    );

ALTER TABLE consents
    DROP CONSTRAINT consents_status_chk;

ALTER TABLE consents
    ADD CONSTRAINT consents_status_chk CHECK (
        status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'REVOKED')
    );
