# Database schema theo service

Tài liệu này mô tả schema cuối cùng sau khi áp dụng toàn bộ Flyway migration trong `services/*/src/main/resources/db/migration`.
Migration là nguồn sự thật; entity hoặc tài liệu schema cũ có thể chưa phản ánh các lần thay đổi sau.

## Tổng quan

| Service | Database | Hệ quản trị | Số bảng ứng dụng |
|---|---|---|---:|
| Identity | `identity_db` | MySQL | 6 |
| Store | `store_db` | MySQL | 4 |
| Catalog & Inventory | `catalog_db` | PostgreSQL | 9 |
| Order | `order_db` | MySQL | 7 |
| Payment & Finance | `finance_db` | PostgreSQL | 10 |
| **Tổng** | | | **36** |

`api-gateway` và `building-blocks` không sở hữu database riêng. Mỗi service quản lý database của mình; ID tham chiếu đến dữ liệu ở service khác thường là scalar ID, không phải foreign key xuyên database. Flyway có thể tạo thêm `flyway_schema_history`; bảng hệ thống này không tính trong danh sách bảng ứng dụng bên dưới.

## Identity — `identity_db` (MySQL)

### `users`

Tài khoản, vai trò và trạng thái người dùng.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, auto-increment |
| `role` | `VARCHAR(20)` | NOT NULL; `ADMIN`, `STORE_OWNER`, `STORE_STAFF` hoặc `CUSTOMER` |
| `email` | `VARCHAR(100)` | NOT NULL, UNIQUE |
| `password_hash` | `VARCHAR(255)` | Có thể NULL; cần password hoặc `google_sub` |
| `full_name` | `VARCHAR(100)` | NOT NULL |
| `phone` | `VARCHAR(20)` | Có thể NULL |
| `store_id` | `BIGINT` | Có thể NULL; NOT NULL với `STORE_STAFF` |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `ACTIVE` |
| `must_change_password` | `BOOLEAN` | NOT NULL, mặc định `FALSE` |
| `created_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |
| `token_version` | `BIGINT` | NOT NULL, mặc định `0`; vô hiệu hóa token cũ |
| `address` | `VARCHAR(255)` | Có thể NULL |
| `latitude` | `DECIMAL(10,8)` | Có thể NULL |
| `longitude` | `DECIMAL(11,8)` | Có thể NULL |
| `google_sub` | `VARCHAR(255)` | Có thể NULL, UNIQUE |
| `deleted_at` | `DATETIME(6)` | Có thể NULL; xóa mềm |

CHECK: vai trò phải thuộc tập được hỗ trợ; chỉ `STORE_STAFF` mới có `store_id`; phải có password hash hoặc Google subject. Có index `idx_users_store_staff_active(role, store_id, deleted_at)`.

### `audit_logs`

Audit log bất biến. `actor_id` tham chiếu `users.id`.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, auto-increment |
| `actor_id` | `BIGINT` | Có thể NULL, FK → `users.id` |
| `action` | `VARCHAR(40)` | NOT NULL |
| `entity_type` | `VARCHAR(20)` | NOT NULL |
| `entity_id` | `BIGINT` | NOT NULL |
| `amount` | `DECIMAL(14,0)` | Có thể NULL |
| `detail` | `VARCHAR(500)` | Có thể NULL |
| `created_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |

Indexes: `idx_audit_entity(entity_type, entity_id)`, `idx_audit_time(created_at)`. Trigger chặn UPDATE và DELETE.

### `store_status_projection`

Bản chiếu trạng thái cửa hàng dùng trong Identity; `store_id` và `owner_id` không có FK sang `store_db`.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `store_id` | `BIGINT` | PK |
| `owner_id` | `BIGINT` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL; một trong `APPROVED`, `REJECTED`, `LOCKED` |
| `aggregate_version` | `BIGINT` | NOT NULL |
| `updated_at` | `DATETIME(6)` | NOT NULL, mặc định thời gian hiện tại |

### `email_otps`

OTP theo loại tác vụ và email. Bảng `registration_email_otps` cũ đã được chuyển dữ liệu sang đây rồi xóa.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `otp_type` | `VARCHAR(32)` | PK một phần, NOT NULL |
| `email` | `VARCHAR(255)` | PK một phần, NOT NULL |
| `code_hash` | `CHAR(64)` | NOT NULL |
| `expires_at` | `DATETIME(6)` | NOT NULL |
| `resend_after` | `DATETIME(6)` | NOT NULL |
| `attempts` | `INT` | NOT NULL, mặc định `0` |
| `created_at` | `DATETIME(6)` | NOT NULL |

PK: (`otp_type`, `email`).

### `outbox_events`

Event do Identity tạo, chờ publisher gửi lên RabbitMQ.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `event_id` | `CHAR(36)` | PK |
| `aggregate_type` | `VARCHAR(80)` | NOT NULL |
| `aggregate_id` | `VARCHAR(80)` | NOT NULL |
| `aggregate_version` | `BIGINT` | NOT NULL |
| `event_type` | `VARCHAR(100)` | NOT NULL |
| `schema_version` | `INT` | NOT NULL, mặc định `1` |
| `payload` | `JSON` | NOT NULL |
| `occurred_at` | `DATETIME(6)` | NOT NULL |
| `published_at` | `DATETIME(6)` | Có thể NULL |
| `attempts` | `INT` | NOT NULL, mặc định `0` |
| `next_attempt_at` | `DATETIME(6)` | Có thể NULL |
| `last_error` | `TEXT` | Có thể NULL |

Index: `idx_outbox_pending(published_at, next_attempt_at, occurred_at)`.

### `inbox_events`

Chống xử lý lặp event của từng consumer.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `consumer_name` | `VARCHAR(100)` | PK một phần, NOT NULL |
| `event_id` | `CHAR(36)` | PK một phần, NOT NULL |
| `processed_at` | `DATETIME(6)` | NOT NULL |

PK: (`consumer_name`, `event_id`).

## Store — `store_db` (MySQL)

### `stores`

Hồ sơ gốc của cửa hàng; `owner_id` là ID Identity, không có FK xuyên database.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, auto-increment |
| `owner_id` | `BIGINT` | NOT NULL, UNIQUE |
| `name` | `VARCHAR(150)` | NOT NULL |
| `description` | `TEXT` | Có thể NULL |
| `phone` | `VARCHAR(20)` | NOT NULL |
| `address` | `VARCHAR(255)` | NOT NULL |
| `latitude` | `DECIMAL(10,8)` | NOT NULL |
| `longitude` | `DECIMAL(11,8)` | NOT NULL |
| `image_url` | `VARCHAR(255)` | Có thể NULL |
| `license_image_url` | `VARCHAR(255)` | NOT NULL |
| `open_time` | `TIME` | NOT NULL |
| `close_time` | `TIME` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `PENDING` |
| `reject_reason` | `VARCHAR(255)` | Có thể NULL |
| `commission_rate` | `DECIMAL(5,2)` | NOT NULL, mặc định `15.00` |
| `bank_name` | `VARCHAR(100)` | NOT NULL |
| `bank_account_no` | `VARCHAR(30)` | NOT NULL |
| `bank_account_name` | `VARCHAR(100)` | NOT NULL |
| `created_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |
| `updated_at` | `DATETIME(6)` | NOT NULL, tự cập nhật khi row thay đổi |

CHECK: `close_time > open_time`; `commission_rate` từ `0` đến `50`. Index: `idx_stores_status_geo(status, latitude, longitude)`.

### `reviews`

Đánh giá của khách hàng cho đơn hàng. `order_id` và `customer_id` là tham chiếu scalar đến service khác.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, auto-increment |
| `order_id` | `BIGINT` | NOT NULL, UNIQUE; mỗi đơn được đánh giá tối đa một lần |
| `customer_id` | `BIGINT` | NOT NULL |
| `store_id` | `BIGINT` | NOT NULL, FK → `stores.id` |
| `rating` | `TINYINT` | NOT NULL, CHECK từ `1` đến `5` |
| `comment` | `TEXT` | Có thể NULL |
| `created_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |
| `customer_name` | `VARCHAR(100)` | NOT NULL, mặc định `Khách hàng` |

### `outbox_events`

Các cột cơ sở giống Outbox Identity, với `event_id CHAR(36)` và `payload JSON`. Store bổ sung `claim_token CHAR(36)` và `claim_until DATETIME(6)` để publisher lease event; có index `idx_outbox_claim(published_at, next_attempt_at, claim_until, occurred_at)` cùng `idx_outbox_pending(published_at, next_attempt_at, occurred_at)`.

### `inbox_events`

Các cột: `consumer_name VARCHAR(100) NOT NULL`, `event_id CHAR(36) NOT NULL`, `processed_at DATETIME(6) NOT NULL`. PK: (`consumer_name`, `event_id`).

## Catalog & Inventory — `catalog_db` (PostgreSQL)

### `categories`

Danh mục thuộc một cửa hàng. `store_id` là ID Store, không có FK xuyên database.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, identity |
| `name` | `VARCHAR(100)` | NOT NULL |
| `image_url` | `VARCHAR(255)` | Có thể NULL |
| `sort_order` | `INT` | NOT NULL, mặc định `0` |
| `store_id` | `BIGINT` | NOT NULL |
| `description` | `VARCHAR(1000)` | Có thể NULL |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |
| `archived_at` | `TIMESTAMPTZ` | Có thể NULL; NULL nghĩa là chưa archive |

Unique active name: (`store_id`, `lower(name)`) khi `archived_at IS NULL`. Unique (`id`, `store_id`) phục vụ FK ghép từ `rescue_batches`. Indexes: `idx_categories_store_sort(store_id, sort_order, id)` và partial `idx_categories_store_active_sort` cho category chưa archive.

### `rescue_batches`

Túi/campaign cứu hộ do cửa hàng đăng bán.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, identity |
| `store_id` | `BIGINT` | NOT NULL; tham chiếu Store |
| `category_id` | `BIGINT` | NOT NULL |
| `title` | `VARCHAR(150)` | NOT NULL |
| `description` | `TEXT` | Có thể NULL |
| `image_url` | `VARCHAR(255)` | Có thể NULL |
| `original_price` | `DECIMAL(12,0)` | NOT NULL |
| `rescue_price` | `DECIMAL(12,0)` | NOT NULL |
| `quantity` | `INT` | NOT NULL |
| `remaining_quantity` | `INT` | NOT NULL |
| `pickup_start` | `TIMESTAMP` | NOT NULL |
| `pickup_end` | `TIMESTAMP` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `AVAILABLE` |
| `created_at` | `TIMESTAMP` | NOT NULL, mặc định thời gian hiện tại |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |
| `deleted_at` | `TIMESTAMPTZ` | Có thể NULL; xóa mềm |

FK ghép (`category_id`, `store_id`) → `categories(id, store_id)`, bảo đảm batch dùng category của cùng cửa hàng. CHECK: `0 < rescue_price <= original_price * 0.6`; số lượng hợp lệ; `pickup_end > pickup_start`. Indexes: `idx_batch_listing(status, pickup_end)`, `idx_batch_store_status_deleted(store_id, status, deleted_at)`.

### `stock_movements`

Sổ biến động kho; bảng append-only.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, identity |
| `batch_id` | `BIGINT` | NOT NULL, FK → `rescue_batches.id` |
| `change_qty` | `INT` | NOT NULL, khác `0` |
| `reason` | `VARCHAR(20)` | NOT NULL |
| `order_id` | `BIGINT` | Có thể NULL; phải có với `ORDERED`/`RETURNED` |
| `actor_id` | `BIGINT` | Có thể NULL; tham chiếu scalar |
| `remaining_after` | `INT` | NOT NULL, >= `0` |
| `note` | `VARCHAR(255)` | Có thể NULL |
| `created_at` | `TIMESTAMP` | NOT NULL, mặc định thời gian hiện tại |

CHECK: `LISTED`, `ADDED`, `RETURNED` yêu cầu `change_qty > 0`; `REMOVED`, `ORDERED` yêu cầu `< 0`. Index: `idx_stock_batch(batch_id, created_at)`. Trigger chặn UPDATE/DELETE.

### `stock_reservations`

Đợt giữ kho cho một order.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `reservation_id` | `UUID` | PK |
| `order_id` | `BIGINT` | Có thể NULL |
| `request_hash` | `VARCHAR(64)` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL; `HELD`, `COMMITTED`, `RELEASED` hoặc `EXPIRED` |
| `pickup_start` | `TIMESTAMP` | NOT NULL |
| `pickup_end` | `TIMESTAMP` | NOT NULL |
| `expires_at` | `TIMESTAMPTZ` | NOT NULL |
| `created_at` | `TIMESTAMPTZ` | NOT NULL, mặc định `now()` |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |

### `stock_reservation_items`

Các batch và số lượng trong reservation.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `reservation_id` | `UUID` | PK một phần, FK → `stock_reservations.reservation_id` |
| `batch_id` | `BIGINT` | PK một phần, FK → `rescue_batches.id` |
| `quantity` | `INT` | NOT NULL, CHECK > `0` |
| `unit_price` | `NUMERIC(12,0)` | NOT NULL |

PK: (`reservation_id`, `batch_id`).

### `legacy_unassigned_categories`

Lưu category cũ không thể xác định cửa hàng sở hữu trong migration chuyển sang category theo store.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `original_id` | `BIGINT` | PK |
| `name` | `VARCHAR(100)` | NOT NULL |
| `description` | `VARCHAR(1000)` | Có thể NULL |
| `image_url` | `VARCHAR(255)` | Có thể NULL |
| `sort_order` | `INT` | NOT NULL |

### `store_status_projection`

Bản chiếu hồ sơ/trạng thái Store để Catalog truy vấn cục bộ; không có FK xuyên database.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `store_id` | `BIGINT` | PK |
| `owner_id` | `BIGINT` | NOT NULL, UNIQUE |
| `status` | `VARCHAR(20)` | NOT NULL; `PENDING`, `APPROVED`, `REJECTED` hoặc `LOCKED` |
| `aggregate_version` | `BIGINT` | NOT NULL, CHECK > `0` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL, mặc định `now()` |
| `latitude` | `NUMERIC(10,8)` | Có thể NULL, trong khoảng -90..90 |
| `longitude` | `NUMERIC(11,8)` | Có thể NULL, trong khoảng -180..180 |
| `store_name` | `VARCHAR(200)` | Có thể NULL |
| `description` | `TEXT` | Có thể NULL |
| `phone` | `VARCHAR(30)` | Có thể NULL |
| `address` | `TEXT` | Có thể NULL |
| `image_url` | `TEXT` | Có thể NULL |
| `open_time` | `TIME` | Có thể NULL |
| `close_time` | `TIME` | Có thể NULL |
| `rating` | `NUMERIC(3,2)` | NOT NULL, mặc định `0`, CHECK 0..5 |
| `review_count` | `BIGINT` | NOT NULL, mặc định `0`, CHECK >= 0 |
| `profile_version` | `BIGINT` | NOT NULL, mặc định `0`, CHECK >= 0 |

### `outbox_events`

Các cột: `event_id UUID` (PK), `aggregate_type VARCHAR(80) NOT NULL`, `aggregate_id VARCHAR(80) NOT NULL`, `aggregate_version BIGINT NOT NULL`, `event_type VARCHAR(100) NOT NULL`, `schema_version INT NOT NULL DEFAULT 1`, `payload JSONB NOT NULL`, `occurred_at TIMESTAMPTZ NOT NULL`, `published_at TIMESTAMPTZ NULL`, `attempts INT NOT NULL DEFAULT 0`, `next_attempt_at TIMESTAMPTZ NULL`, `last_error TEXT NULL`. Partial index `idx_outbox_pending(occurred_at)` cho event chưa publish.

### `inbox_events`

Các cột: `consumer_name VARCHAR(100) NOT NULL`, `event_id UUID NOT NULL`, `processed_at TIMESTAMPTZ NOT NULL`. PK: (`consumer_name`, `event_id`).

## Order — `order_db` (MySQL)

### `cart_items`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `customer_id` | `BIGINT` | PK một phần, NOT NULL; tham chiếu Identity |
| `batch_id` | `BIGINT` | PK một phần, NOT NULL; tham chiếu Catalog |
| `quantity` | `INT` | NOT NULL, CHECK từ `1` đến `5` |
| `added_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |

PK: (`customer_id`, `batch_id`).

### `orders`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, auto-increment |
| `order_code` | `VARCHAR(30)` | NOT NULL, UNIQUE |
| `customer_id` | `BIGINT` | NOT NULL; tham chiếu Identity |
| `store_id` | `BIGINT` | NOT NULL; tham chiếu Store |
| `item_count` | `INT` | NOT NULL, CHECK > `0` |
| `total_amount` | `DECIMAL(12,0)` | NOT NULL, > `0` |
| `commission_rate` | `DECIMAL(5,2)` | NOT NULL |
| `commission_amount` | `DECIMAL(12,0)` | NOT NULL; bằng tổng tiền × tỷ lệ hoa hồng |
| `store_earning` | `DECIMAL(12,0)` | NOT NULL; bằng tổng tiền trừ hoa hồng |
| `pickup_start` | `DATETIME` | NOT NULL |
| `pickup_end` | `DATETIME` | NOT NULL, sau `pickup_start` |
| `pickup_code` | `VARCHAR(10)` | NOT NULL, UNIQUE |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `PENDING_PAYMENT` |
| `payment_status` | `VARCHAR(20)` | NOT NULL, mặc định `UNPAID` |
| `cancel_reason` | `VARCHAR(255)` | Có thể NULL |
| `cancelled_by` | `BIGINT` | Có thể NULL; tham chiếu scalar |
| `cancelled_at` | `DATETIME` | Có thể NULL |
| `handled_by` | `BIGINT` | Có thể NULL; tham chiếu scalar |
| `payment_expires_at` | `DATETIME` | NOT NULL |
| `completed_at` | `DATETIME` | Có thể NULL; bắt buộc với `COMPLETED`/`NO_SHOW` |
| `created_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |
| `reservation_id` | `VARCHAR(36)` | Có thể NULL, UNIQUE; ID reservation ở Catalog |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |

CHECK: `pickup_end > pickup_start`; tiền và hoa hồng nhất quán. Indexes: `idx_orders_store(store_id, status, created_at)`, `idx_orders_customer(customer_id, created_at)`, `idx_orders_reservation(reservation_id)`.

### `order_items`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, auto-increment |
| `order_id` | `BIGINT` | NOT NULL, FK → `orders.id` |
| `batch_id` | `BIGINT` | NOT NULL; tham chiếu Catalog |
| `quantity` | `INT` | NOT NULL, CHECK từ `1` đến `5` |
| `unit_price` | `DECIMAL(12,0)` | NOT NULL |
| `subtotal` | `DECIMAL(12,0)` | NOT NULL; bằng `unit_price * quantity` |

UNIQUE: (`order_id`, `batch_id`).

### `idempotency_keys`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `key` | `VARCHAR(128)` | PK |
| `target_type` | `VARCHAR(50)` | NOT NULL |
| `target_id` | `VARCHAR(64)` | NOT NULL |
| `response_body` | `TEXT` | Có thể NULL |
| `created_at` | `DATETIME` | NOT NULL, mặc định thời gian hiện tại |

### `reservation_recovery`

Theo dõi việc khôi phục reservation/order bị gián đoạn.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `reservation_id` | `CHAR(36)` | PK |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `PENDING`; `PENDING`, `RECOVERING`, `ORDERED` hoặc `RELEASED` |
| `order_id` | `BIGINT` | Có thể NULL |
| `attempts` | `INT` | NOT NULL, mặc định `0` |
| `next_attempt_at` | `DATETIME(6)` | NOT NULL, mặc định thời gian hiện tại |
| `last_error` | `VARCHAR(500)` | Có thể NULL |
| `created_at` | `DATETIME(6)` | NOT NULL, mặc định thời gian hiện tại |
| `updated_at` | `DATETIME(6)` | NOT NULL, mặc định thời gian hiện tại |

Index: `idx_recovery_due(status, next_attempt_at)`.

### `outbox_events`

Các cột: `event_id CHAR(36)` (PK), `aggregate_type VARCHAR(80) NOT NULL`, `aggregate_id VARCHAR(80) NOT NULL`, `aggregate_version BIGINT NOT NULL`, `event_type VARCHAR(100) NOT NULL`, `schema_version INT NOT NULL DEFAULT 1`, `payload JSON NOT NULL`, `occurred_at DATETIME(6) NOT NULL`, `published_at DATETIME(6) NULL`, `attempts INT NOT NULL DEFAULT 0`, `next_attempt_at DATETIME(6) NULL`, `last_error TEXT NULL`. Index `idx_outbox_pending(published_at, next_attempt_at, occurred_at)`.

### `inbox_events`

Các cột: `consumer_name VARCHAR(100) NOT NULL`, `event_id CHAR(36) NOT NULL`, `processed_at DATETIME(6) NOT NULL`. PK: (`consumer_name`, `event_id`).

## Payment & Finance — `finance_db` (PostgreSQL)

### `payments`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, identity |
| `order_id` | `BIGINT` | NOT NULL; tham chiếu Order |
| `amount` | `DECIMAL(12,0)` | NOT NULL |
| `txn_ref` | `VARCHAR(64)` | NOT NULL, UNIQUE |
| `gateway_txn_no` | `VARCHAR(64)` | Có thể NULL |
| `bank_code` | `VARCHAR(20)` | Có thể NULL |
| `response_code` | `VARCHAR(10)` | Có thể NULL |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `PENDING` |
| `paid_at` | `TIMESTAMP` | Có thể NULL |
| `created_at` | `TIMESTAMP` | NOT NULL, mặc định thời gian hiện tại |
| `customer_id` | `BIGINT` | Có thể NULL; tham chiếu Identity |
| `idempotency_key` | `VARCHAR(100)` | Có thể NULL |
| `payment_url` | `TEXT` | Có thể NULL |
| `expires_at` | `TIMESTAMP` | Có thể NULL |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |
| `gateway_create_date` | `VARCHAR(14)` | Có thể NULL; timestamp gửi QueryDR |

UNIQUE: (`customer_id`, `idempotency_key`); partial unique index chỉ cho một payment `PENDING`/`SUCCESS` trên mỗi `order_id`; index `idx_finance_payment_order(order_id)`.

### `refunds`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, identity |
| `refund_code` | `VARCHAR(30)` | NOT NULL, UNIQUE |
| `order_id` | `BIGINT` | NOT NULL, UNIQUE; tham chiếu Order |
| `payment_id` | `BIGINT` | NOT NULL, FK → `payments.id` |
| `amount` | `DECIMAL(12,0)` | NOT NULL, CHECK > `0` |
| `reason` | `VARCHAR(30)` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `PENDING` |
| `gateway_ref` | `VARCHAR(100)` | Có thể NULL |
| `note` | `VARCHAR(255)` | Có thể NULL |
| `requested_by` | `BIGINT` | Có thể NULL |
| `requested_at` | `TIMESTAMP` | NOT NULL, mặc định thời gian hiện tại |
| `processed_by` | `BIGINT` | Có thể NULL |
| `processed_at` | `TIMESTAMP` | Có thể NULL |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |

Nếu `status = COMPLETED`, `processed_at` và `gateway_ref` phải có giá trị.

### `payouts`

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `id` | `BIGINT` | PK, identity |
| `payout_code` | `VARCHAR(30)` | NOT NULL, UNIQUE |
| `store_id` | `BIGINT` | NOT NULL; tham chiếu Store |
| `period_from` | `DATE` | NOT NULL |
| `period_to` | `DATE` | NOT NULL, >= `period_from` |
| `order_count` | `INT` | NOT NULL, > `0` |
| `gross_amount` | `DECIMAL(14,0)` | NOT NULL |
| `commission_amount` | `DECIMAL(14,0)` | NOT NULL |
| `net_amount` | `DECIMAL(14,0)` | NOT NULL, bằng gross trừ commission |
| `bank_name` | `VARCHAR(100)` | NOT NULL |
| `bank_account_no` | `VARCHAR(30)` | NOT NULL |
| `bank_account_name` | `VARCHAR(100)` | NOT NULL |
| `status` | `VARCHAR(20)` | NOT NULL, mặc định `PENDING` |
| `transfer_ref` | `VARCHAR(100)` | Có thể NULL |
| `note` | `VARCHAR(255)` | Có thể NULL |
| `created_by` | `BIGINT` | NOT NULL |
| `created_at` | `TIMESTAMP` | NOT NULL, mặc định thời gian hiện tại |
| `paid_by` | `BIGINT` | Có thể NULL |
| `paid_at` | `TIMESTAMP` | Có thể NULL |
| `idempotency_key` | `VARCHAR(100)` | Có thể NULL |
| `aggregate_version` | `BIGINT` | NOT NULL, mặc định `1` |

Nếu `status = PAID`, `paid_at` và `transfer_ref` phải có. UNIQUE: (`created_by`, `idempotency_key`).

### `order_snapshots`

Bản chiếu Order dùng cho báo cáo/đối soát Finance; `order_id`/`store_id` không có FK xuyên database.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `order_id` | `BIGINT` | PK |
| `store_id` | `BIGINT` | NOT NULL |
| `status` | `VARCHAR(30)` | NOT NULL |
| `payment_status` | `VARCHAR(30)` | NOT NULL |
| `total_amount` | `NUMERIC(12,0)` | NOT NULL |
| `commission_amount` | `NUMERIC(12,0)` | NOT NULL |
| `store_earning` | `NUMERIC(12,0)` | NOT NULL |
| `completed_at` | `TIMESTAMP` | Có thể NULL |
| `aggregate_version` | `BIGINT` | NOT NULL |
| `last_event_id` | `UUID` | NOT NULL |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL, mặc định `now()` |

Index: `idx_finance_snapshot_store_date(store_id, completed_at)`.

### `payout_items`

Các đơn được đưa vào payout; `active` cho phép giữ lịch sử khi item không còn hiệu lực.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `payout_id` | `BIGINT` | PK một phần, FK → `payouts.id` |
| `order_id` | `BIGINT` | PK một phần, FK → `order_snapshots.order_id` |
| `gross_amount` | `NUMERIC(12,0)` | NOT NULL |
| `commission_amount` | `NUMERIC(12,0)` | NOT NULL |
| `net_amount` | `NUMERIC(12,0)` | NOT NULL |
| `active` | `BOOLEAN` | NOT NULL, mặc định `TRUE` |

PK: (`payout_id`, `order_id`). Partial unique index `uq_payout_order_active(order_id)` cho row active.

### `finance_refund_requests`

Inbox/deduplication cho yêu cầu hoàn tiền theo order.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `order_id` | `BIGINT` | PK |
| `amount` | `NUMERIC(12,0)` | NOT NULL |
| `reason` | `VARCHAR(30)` | NOT NULL |
| `event_id` | `UUID` | NOT NULL |
| `correlation_id` | `UUID` | NOT NULL |
| `actor_id` | `BIGINT` | Có thể NULL |
| `created_at` | `TIMESTAMPTZ` | NOT NULL, mặc định `now()` |

### `payment_reconciliations`

Trạng thái QueryDR/đối soát của một payment.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `payment_id` | `BIGINT` | PK, FK → `payments.id` |
| `state` | `VARCHAR(24)` | NOT NULL, mặc định `WAITING`; `WAITING`, `IN_PROGRESS`, `RETRY`, `MANUAL_REVIEW` hoặc `RESOLVED` |
| `attempts` | `INT` | NOT NULL, mặc định `0` |
| `next_attempt_at` | `TIMESTAMPTZ` | Có thể NULL |
| `last_checked_at` | `TIMESTAMPTZ` | Có thể NULL |
| `last_code` | `VARCHAR(64)` | Có thể NULL |
| `claim_token` | `UUID` | Có thể NULL |
| `claim_until` | `TIMESTAMPTZ` | Có thể NULL |

### `payment_inquiry_attempts`

Lịch sử từng lần đối soát thủ công/QueryDR.

| Cột | Kiểu dữ liệu | Ràng buộc / mặc định |
|---|---|---|
| `request_id` | `UUID` | PK |
| `payment_id` | `BIGINT` | NOT NULL, FK → `payments.id` |
| `actor_id` | `BIGINT` | Có thể NULL |
| `requested_at` | `TIMESTAMPTZ` | NOT NULL |
| `completed_at` | `TIMESTAMPTZ` | Có thể NULL |
| `outcome` | `VARCHAR(24)` | NOT NULL |
| `result_code` | `VARCHAR(64)` | Có thể NULL |
| `gateway_status` | `VARCHAR(10)` | Có thể NULL |

Index: `idx_payment_inquiry_history(payment_id, requested_at DESC)`. Ngoài ra có partial index `idx_pending_payment_expiry(expires_at, id)` cho payment `PENDING`.

### `outbox_events`

Các cột: `event_id UUID` (PK), `aggregate_type VARCHAR(80) NOT NULL`, `aggregate_id VARCHAR(80) NOT NULL`, `aggregate_version BIGINT NOT NULL`, `event_type VARCHAR(100) NOT NULL`, `schema_version INT NOT NULL DEFAULT 1`, `payload JSONB NOT NULL`, `occurred_at TIMESTAMPTZ NOT NULL`, `published_at TIMESTAMPTZ NULL`, `attempts INT NOT NULL DEFAULT 0`, `next_attempt_at TIMESTAMPTZ NULL`, `last_error TEXT NULL`, `claim_token UUID NULL`, `claimed_until TIMESTAMPTZ NULL`. Partial index `idx_outbox_pending(occurred_at)` cho event chưa publish.

### `inbox_events`

Các cột: `consumer_name VARCHAR(100) NOT NULL`, `event_id UUID NOT NULL`, `processed_at TIMESTAMPTZ NOT NULL`. PK: (`consumer_name`, `event_id`).

## Quan hệ và ranh giới dữ liệu

- FK chỉ được tạo trong database của service sở hữu quan hệ. Ví dụ `reviews.store_id → stores.id`, `order_items.order_id → orders.id`, `refunds.payment_id → payments.id`.
- Các ID như `owner_id`, `customer_id`, `store_id`, `batch_id`, `order_id`, `actor_id` giữa các service là tham chiếu logic; tính đúng đắn được kiểm tra qua API/event thay vì FK xuyên database.
- `outbox_events` lưu event chờ publish; `inbox_events` lưu dấu đã xử lý để consumer chống duplicate. Đây là bảng kỹ thuật, không phải bảng nghiệp vụ.
- `store_status_projection` trong Identity và Catalog là hai bản chiếu độc lập, mỗi service dùng cho truy vấn riêng của mình.

## Nguồn migration

- [Identity migrations](../services/identity-service/src/main/resources/db/migration/)
- [Store migrations](../services/store-service/src/main/resources/db/migration/)
- [Catalog migrations](../services/catalog-inventory-service/src/main/resources/db/migration/)
- [Order migrations](../services/order-service/src/main/resources/db/migration/)
- [Finance migrations](../services/payment-finance-service/src/main/resources/db/migration/)
