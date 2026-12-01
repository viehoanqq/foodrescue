-- Reservation version cho event: HELD=1, COMMITTED=2, RELEASED=2 (từ HELD) hoặc 3 (từ COMMITTED).
-- Dòng cũ giữ version 1; chỉ ảnh hưởng aggregateVersion của event stock.released.v1 phát sau này.
ALTER TABLE stock_reservations ADD COLUMN aggregate_version BIGINT NOT NULL DEFAULT 1;
