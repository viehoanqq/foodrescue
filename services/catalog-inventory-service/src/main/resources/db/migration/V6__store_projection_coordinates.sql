ALTER TABLE store_status_projection
    ADD COLUMN latitude NUMERIC(10, 8),
    ADD COLUMN longitude NUMERIC(11, 8);

ALTER TABLE store_status_projection
    DROP CONSTRAINT chk_store_projection_status,
    ADD CONSTRAINT chk_store_projection_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'LOCKED'));
