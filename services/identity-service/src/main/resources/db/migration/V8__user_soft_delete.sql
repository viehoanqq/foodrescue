ALTER TABLE users ADD COLUMN deleted_at DATETIME(6) NULL;

CREATE INDEX idx_users_store_staff_active ON users (role, store_id, deleted_at);
