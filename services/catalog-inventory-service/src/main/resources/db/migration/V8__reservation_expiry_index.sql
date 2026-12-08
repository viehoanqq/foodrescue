CREATE INDEX idx_reservation_expiry
    ON stock_reservations(status, expires_at);
