ALTER TABLE orders
    ADD COLUMN reservation_commit_status VARCHAR(20) NOT NULL DEFAULT 'NOT_REQUIRED',
    ADD COLUMN reservation_commit_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN reservation_commit_next_attempt_at DATETIME NULL;

UPDATE orders
SET reservation_commit_status = 'PENDING'
WHERE reservation_id IS NOT NULL
  AND payment_status = 'PAID'
  AND status IN ('CONFIRMED', 'COMPLETED', 'NO_SHOW');

CREATE INDEX idx_orders_reservation_commit
    ON orders(reservation_commit_status, payment_status, status, reservation_commit_next_attempt_at, id);
