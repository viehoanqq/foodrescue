-- Preserve the exact PAY timestamp used in QueryDR, not a later persistence timestamp.
ALTER TABLE payments ADD COLUMN gateway_create_date VARCHAR(14);
UPDATE payments SET gateway_create_date = substring(payment_url FROM '[?&]vnp_CreateDate=([0-9]{14})');

CREATE TABLE payment_reconciliations (
    payment_id BIGINT PRIMARY KEY REFERENCES payments(id),
    state VARCHAR(24) NOT NULL DEFAULT 'WAITING',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ,
    last_checked_at TIMESTAMPTZ,
    last_code VARCHAR(64),
    claim_token UUID,
    claim_until TIMESTAMPTZ,
    CONSTRAINT chk_reconciliation_state CHECK (state IN ('WAITING','IN_PROGRESS','RETRY','MANUAL_REVIEW','RESOLVED'))
);
CREATE TABLE payment_inquiry_attempts (
    request_id UUID PRIMARY KEY,
    payment_id BIGINT NOT NULL REFERENCES payments(id),
    actor_id BIGINT,
    requested_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    outcome VARCHAR(24) NOT NULL,
    result_code VARCHAR(64),
    gateway_status VARCHAR(10)
);
CREATE INDEX idx_payment_inquiry_history ON payment_inquiry_attempts(payment_id, requested_at DESC);
CREATE INDEX idx_pending_payment_expiry ON payments(expires_at, id) WHERE status='PENDING';
