# DANH MỤC MẪU BÁO CÁO ĐỒ ÁN MÔN HỌC J2EE — ĐỀ TÀI: FOODRESCUE

> **Mục đích tài liệu:** Cung cấp khung mục lục chuẩn học thuật cho báo cáo Đồ án môn học J2EE (kiến trúc Microservices với Java 17 / Spring Boot), kèm gợi ý nội dung chi tiết bám sát mã nguồn thực tế của **FoodRescue** tại thời điểm hiện tại.
> **Cách dùng:** Khi xuất sang Word/PDF để nộp, giữ phần **Khung mục lục & nội dung chính**, thay các khối `[Ghi chú viết bài / Cần chụp hình]` bằng số liệu thực tế, biểu đồ và ảnh minh họa của nhóm.

---

## QUY ƯỚC TRẠNG THÁI KHI VIẾT BÁO CÁO TRƯỚC KHI CODE HOÀN THIỆN 100%

Trước khi viết từng chương, nhóm cần thống nhất cách trình bày để báo cáo **trung thực kỹ thuật** nhưng vẫn **đầy đủ về mặt kiến trúc & thiết kế**:

| Khu vực | Trạng thái thực tế trong repo | Cách viết vào báo cáo ngay lúc này |
| :--- | :--- | :--- |
| **Kiến trúc & Hạ tầng** (`api-gateway`, `building-blocks`, Docker MySQL 8.4, PostgreSQL 17, RabbitMQ 4) | Đã hoàn thiện cấu hình chạy multi-service & Flyway migration | Viết khẳng định ở thì hiện tại, trích dẫn sơ đồ kiến trúc, port và Docker Compose |
| **Backend 5 Microservices** (`identity`, `store`, `catalog-inventory`, `order`, `payment-finance`) | Đã có Entity, Migration `V1..Vn`, UseCase, Controller, Outbox/Inbox & nhiều Unit/Integration Test | Trình bày đầy đủ Thiết kế CSDL, API, Luồng xử lý, Design Patterns và kết quả test |
| **AI Chatbot** (`POST /api/chat`, `GeminiChatService`, `CustomerChatWidget.jsx`) | Đã có Gateway function-calling & Widget trên FE (đang phát triển trên nhánh `feat-chatbot`) | Trình bày ở mục tính năng mở rộng / hỗ trợ khách hàng (kèm lưu ý phạm vi dữ liệu) |
| **Liên kết Reservation `COMMITTED`/`EXPIRED` & Outbox Catalog** | `ReservationStatus` đã tách enum nhưng luồng `COMMITTED`/`EXPIRED` chưa nối xong; Catalog Outbox chưa tách backoff như Store/Finance | Mô tả thiết kế đích trong Chương 3; ghi rõ giới hạn hiện tại trong Chương 7 (*Hạn chế & Hướng phát triển*) |
| **Frontend React** (`OrderFlow`, `CustomerLanding`, `DemoOrders`, `DemoPickup`, `DemoRevenue`, `DemoAdminPage`) | Auth, Store, Catalog quản trị/tìm túi & Chat đã có API client (`identityApi.js`, `storeApi.js`, `catalogApi.js`, `chatApi.js`); luồng Order/Finance FE vẫn đang dùng dữ liệu mẫu `useDemo()` (`localStorage`) | Chèn ảnh UI vào Chương 5 với chú thích minh họa; đồng thời chèn thêm ảnh chạy API thật (Postman/Swagger + DB/RabbitMQ) cho Backend Order & Finance |

> **Lưu ý đính chính tài liệu cũ:** Tài liệu `docs/KienTruc_Microservices_Outbox_RabbitMQ.md` (lập ngày 22/11/2026) từng liệt kê `order_db` dùng PostgreSQL và nhiều API ở trạng thái "Dự kiến". Khi viết báo cáo mới, nhóm **cập nhật theo mã nguồn & `docker-compose.yml` hiện tại**: `identity_db`, `store_db`, `order_db` dùng **MySQL 8.4**; `catalog_db`, `finance_db` dùng **PostgreSQL 17**; và cả 5 service đều đã triển khai API cụ thể.

---

## PHẦN MỞ ĐẦU (Đánh số trang La Mã: i, ii, iii...)

1. **Trang bìa & Trang phụ bìa** *(theo mẫu quy định của Khoa/Trường)*
   - Tên trường, Khoa Công nghệ Thông tin, Bộ môn / Môn học: *Phát triển ứng dụng J2EE / Công nghệ Java*.
   - Tên đề tài: **Xây dựng hệ thống thương mại điện tử giải cứu thực phẩm dư thừa (FoodRescue) theo kiến trúc Microservices**.
   - Giảng viên hướng dẫn, danh sách thành viên nhóm (MSSV, phân công module).
2. **Nhận xét của Giảng viên hướng dẫn / Hội đồng**
3. **Lời cam đoan & Lời cảm ơn**
4. **Tóm tắt đề tài (Abstract)** *(khoảng 150–250 từ nêu bài toán lãng phí thực phẩm cuối ngày, giải pháp Microservices với Java 17/Spring Boot, RabbitMQ Outbox/Inbox, VNPay và React).*
5. **Mục lục** *(tự động cập nhật bằng Heading trong Word)*
6. **Danh mục hình vẽ** *(Kiến trúc hệ thống, ERD 5 DB, Sequence diagram đặt đơn/thanh toán/hoàn tiền, State machine, Ảnh giao diện)*
7. **Danh mục bảng biểu** *(Bảng phân công, Bảng công nghệ, Bảng endpoint API, Bảng ma trận sự kiện RabbitMQ, Bảng kịch bản kiểm thử)*
8. **Danh mục từ viết tắt & thuật ngữ** *(API, JWT, OTP, RBAC, DTO, JPA, AMQP, DLQ, IPN, HMAC, ETA, OSRM, SPA, CORS...)*

---

## CHƯƠNG 1. TỔNG QUAN ĐỀ TÀI

### 1.1. Đặt vấn đề & Lý do chọn đề tài
- Thực trạng lãng phí thực phẩm (bánh mì, đồ ăn chế biến sẵn, nông sản cuối ngày) tại các cửa hàng bán lẻ / tiệm ăn.
- Nhu cầu của người tiêu dùng muốn mua thực phẩm chất lượng với mức giá tiết kiệm (tối đa theo chính sách giảm sâu — trong hệ thống quy định giá giải cứu không vượt quá ngưỡng quy định so với giá gốc).
- Lý do chọn **Java / Spring Boot (J2EE hiện đại)** kết hợp **Microservices** thay vì Monolith: tách biệt miền nghiệp vụ có độ nhạy cảm khác nhau (định danh, hồ sơ cửa hàng, tồn kho đồng thời cao, đơn hàng & đối soát tài chính), học tập cơ chế giao tiếp đồng bộ/bất đồng bộ thực tế trong hệ thống phân tán.

### 1.2. Mục tiêu đề tài
- **Mục tiêu nghiệp vụ:** Kết nối cửa hàng bán túi thực phẩm giải cứu theo khung giờ nhận hàng cố định (`pickup_start` – `pickup_end`) với khách hàng; hỗ trợ tìm kiếm theo khoảng cách/thời gian di chuyển, đặt đơn giữ chỗ, thanh toán trực tuyến và nhận hàng qua mã pickup.
- **Mục tiêu kỹ thuật J2EE:**
  - Áp dụng **Clean Architecture (Ports & Adapters)** trong từng service Spring Boot 3.
  - Đảm bảo **Database-per-Service** (3 MySQL + 2 PostgreSQL) với Flyway quản lý phiên bản schema.
  - Bảo đảm nhất quán dữ liệu phân tán bằng **Transactional Outbox**, **Idempotent Inbox**, **Idempotency-Key** và **Dead-Letter Queue (DLQ)**.

### 1.3. Đối tượng sử dụng & Phạm vi hệ thống
Trình bày 4 nhóm tác nhân chính (kèm bảng tóm tắt chức năng):
1. **Khách hàng (`CUSTOMER`) & Khách vãng lai:** Tìm kiếm cửa hàng/túi giải cứu, xem đánh giá, giỏ hàng, đặt đơn, thanh toán VNPay, nhận hàng tại quầy, hủy đơn, gửi đánh giá sau hoàn thành, hỏi đáp trợ lý AI (`POST /api/chat`).
2. **Chủ cửa hàng (`STORE_OWNER`):** Đăng ký mở cửa hàng (kèm giấy phép), cập nhật hồ sơ & thông tin ngân hàng chi trả, quản lý nhân viên, danh mục, lô túi giải cứu, theo dõi đơn hàng, doanh thu và kỳ đối soát.
3. **Nhân viên cửa hàng (`STORE_STAFF`):** Quản lý danh mục/lô túi, điều chỉnh tồn kho, tra cứu mã nhận hàng (`pickup code`) và xác nhận giao túi cho khách.
4. **Quản trị viên (`ADMIN`):** Duyệt/từ chối/khóa cửa hàng, thiết lập hoa hồng, quản lý tài khoản người dùng & nhật ký kiểm toán (`audit_logs`), hủy lô túi/đơn vi phạm, xử lý hoàn tiền (`refunds`), tạo & xác nhận chi trả (`payouts`), xem đối soát & dashboard tổng quan.

### 1.4. Bảng phân công công việc & Hiện trạng hoàn thiện hệ thống
- Đưa bảng phân công 4 thành viên theo module (`identity-service`, `store-service`, `catalog-inventory-service`, `order-service`, `payment-finance-service`, `api-gateway` & `frontend`) — tham khảo `contracts/phan-cong-4-nguoi-theo-service.md`.
- Đưa **Bảng đánh giá mức độ hoàn thiện tính đến thời điểm báo cáo** (tách rõ Backend API, Database Migration, Unit/Integration Test và Tích hợp Frontend cho từng phân hệ).

---

## CHƯƠNG 2. CƠ SỞ LÝ THUYẾT & CÔNG NGHỆ SỬ DỤNG

### 2.1. Nền tảng Java & Hệ sinh thái Spring (J2EE hiện đại)
- **Java 17 (LTS):** Record DTO/Value Object, Pattern Matching, Sealed/Switch expression, `java.time` (`ZoneId("Asia/Ho_Chi_Minh")`).
- **Spring Boot 3.3.5 & Maven Multi-Module:** Vai trò `services/pom.xml` quản lý tập trung `api-gateway`, `building-blocks` và 5 microservice nghiệp vụ.
- **Spring Cloud Gateway (`2023.0.2`):** Reactive routing tập trung tại cổng `8080`, điểm cuối kiểm tra sức khỏe tổng hợp (`/api/health`).

### 2.2. Bảo mật & Xác thực phân tán
- **Spring Security + JWT (`jjwt 0.12.6`):** Xác thực stateless, phân quyền theo vai trò (`ROLE_CUSTOMER`, `ROLE_STORE_OWNER`, `ROLE_STORE_STAFF`, `ROLE_ADMIN`).
- **Kiểm tra trạng thái người dùng thời gian thực (`BearerUserFilter` + `IdentityStatusClient`):** Kiểm tra `token_version` và trạng thái khóa tài khoản khi người dùng bị khóa hoặc vừa đổi/reset mật khẩu.
- **Bảo mật giao tiếp nội bộ (`/internal/**`):** Cơ chế header `X-Internal-Key` xác thực qua `InternalKeyVerifier` / `InternalServiceClient`, và tách riêng `FINANCE_STORE_API_KEY` cho dữ liệu nhạy cảm (tài khoản ngân hàng chi trả).
- **Google OAuth & OTP Email:** Xác thực qua Google ID Token và quy trình mã OTP 6 chữ số có thời hạn qua SMTP (`registration_email_otps`, `email_otps`).

### 2.3. Kiến trúc phần mềm & Các Design Pattern áp dụng
*(Mục này tạo điểm nhấn rất tốt khi bảo vệ J2EE — trình bày đúng những pattern có thật trong mã nguồn)*
- **Clean Architecture / Hexagonal Architecture (Ports & Adapters):** Tách `api` (Controller/Mapper) → `application` (`usecase`, `port.in`, `port.out`) → `domain` (`model`, `enums`, `exception`) ← `infrastructure` (`persistence`, `http`, `messaging`).
- **Strategy Pattern:** Giao diện `PaymentGateway` và lớp cài đặt `VnPayGateway` trong `payment-finance-service` — đóng gói thuật toán ký URL & xác thực callback HMAC-SHA512, sẵn sàng mở rộng thêm cổng thanh toán khác (MoMo, Sandbox) mà không sửa UseCase.
- **Rich Domain Enum / State-Guard Pattern:** Gom quy tắc kiểm tra chuyển trạng thái và bất biến miền vào trong Enum (`OrderStatus`, `PaymentStatus`, `StoreStatus`, `BatchStatus`, `ReservationStatus`) thay vì rải điều kiện rời rạc ở nhiều UseCase hoặc sinh quá nhiều lớp con State.
- **API Gateway & Shared Kernel (`building-blocks`):** Chuẩn hóa `EventEnvelope`, `MessagingNames`, bộ lọc JWT và client nội bộ.
- **Transactional Outbox & Idempotent Inbox Pattern:** Bảo đảm ghi thay đổi nghiệp vụ và sự kiện vào cùng một transaction DB cục bộ trước khi đẩy ra RabbitMQ; đầu nhận kiểm tra `inbox_events` để chống xử lý lặp (at-least-once → effectively-once).

### 2.4. Cơ sở dữ liệu & Quản trị phiên bản Schema
- **Đa CSDL theo bản chất dữ liệu (Polyglot Persistence):**
  - **MySQL 8.4:** `identity_db`, `store_db`, `order_db` (giao dịch người dùng, hồ sơ cửa hàng, giỏ hàng & đơn hàng).
  - **PostgreSQL 17:** `catalog_db`, `finance_db` (tận dụng partial unique index, JSONB cho Outbox payload, advisory lock `pg_advisory_xact_lock`, kiểu truy vấn đối soát tài chính).
- **Spring Data JPA / Hibernate + Flyway:** Mỗi service tự quản lý script `V1__baseline.sql` → `Vn__...sql`, đảm bảo tách biệt hoàn toàn giữa các service (không join chéo DB).

### 2.5. Giao tiếp bất đồng bộ với RabbitMQ
- Mô hình Topic Exchange (`foodrescue.events`), Routing Key có version (`*.v1`), Dead-Letter Exchange (`foodrescue.dlx`) và Dead-Letter Queue (`*.dead`).

### 2.6. Frontend & Công cụ hỗ trợ
- **Frontend:** React 18, Vite 8, Ant Design 6, React Router 7, Axios, Leaflet / React-Leaflet (bản đồ cửa hàng), QRCode.react (mã nhận túi), Recharts (biểu đồ thống kê).
- **Hạ tầng & Tích hợp ngoài:** Docker & Docker Compose, OSRM Routing API (tính quãng đường & ETA lái xe), VNPay Sandbox, Google Gemini API (trợ lý chat khách hàng).

---

## CHƯƠNG 3. PHÂN TÍCH & THIẾT KẾ HỆ THỐNG

### 3.1. Phân tích yêu cầu chức năng & phi chức năng
- **Yêu cầu chức năng:** Phân nhóm theo 6 miền: Tài khoản & Phân quyền; Cửa hàng & Đánh giá; Danh mục & Tồn kho túi giải cứu; Giỏ hàng, Đặt đơn & Nhận hàng; Thanh toán, Hoàn tiền & Chi trả; Tư vấn AI & Giám sát.
- **Yêu cầu phi chức năng:**
  - Chống bán vượt tồn kho (*overselling*) khi nhiều khách cùng đặt cuối giờ.
  - Chống lặp thao tác (*idempotency*) khi tạo đơn, tạo link thanh toán, tạo phiếu chi trả và xử lý callback IPN / RabbitMQ.
  - Truy vết sự cố toàn trình qua `X-Correlation-Id` và `audit_logs`.

### 3.2. Đặc tả Use Case & Sơ đồ Use Case
- Vẽ **Sơ đồ Use Case tổng quát** (4 Actor) và **Sơ đồ Use Case chi tiết** cho từng phân hệ:
  1. Phân hệ Identity & Auth
  2. Phân hệ Store & Admin duyệt cửa hàng
  3. Phân hệ Catalog & Inventory
  4. Phân hệ Order & Pickup
  5. Phân hệ Payment, Refund & Payout
- Chọn 4–6 Use Case cốt lõi để viết **Bảng đặc tả Use Case chuẩn** (Tiền điều kiện, Luồng chính, Luồng rẽ nhánh/lỗi, Hậu điều kiện), khuyến nghị chọn: *Đăng ký cửa hàng & Admin duyệt*, *Tạo lô túi giải cứu & Tìm túi gần đây*, *Đặt đơn giữ chỗ tồn kho*, *Thanh toán VNPay & IPN*, *Giao túi tại cửa hàng bằng Pickup Code*, *Tạo kỳ chi trả Payout*.

### 3.3. Thiết kế kiến trúc tổng thể hệ thống
- Chèn **Sơ đồ kiến trúc Microservices FoodRescue**:
  - Client (React SPA) → `api-gateway` (`:8080`) → 5 Backend Services (`8082`..`8086`).
  - Các luồng gọi nội bộ đồng bộ HTTP (`/internal/**` kèm `X-Internal-Key`).
  - Luồng bất đồng bộ qua RabbitMQ (`5672`), bên thứ ba (Google OAuth, SMTP, OSRM, VNPay, Gemini API).

### 3.4. Thiết kế Cơ sở dữ liệu (Database-per-Service)
Trình bày sơ đồ quan hệ (ERD) cho **từng database riêng biệt** (không vẽ gộp khóa ngoại chéo DB):
1. **`identity_db` (MySQL 8.4 — `V1..V7`):** `users`, `audit_logs`, `registration_email_otps`, `email_otps`, `store_status_projection`, `outbox_events`, `inbox_events`.
2. **`store_db` (MySQL 8.4 — `V1..V4`):** `stores`, `reviews`, `outbox_events`, `inbox_events`.
3. **`catalog_db` (PostgreSQL 17 — `V1..V4`):** `categories`, `rescue_batches`, `stock_movements`, `stock_reservations`, `stock_reservation_items`, `store_status_projection`, `outbox_events`, `inbox_events`.
4. **`order_db` (MySQL 8.4 — `V1..V3`):** `cart_items`, `orders`, `order_items`, `idempotency_keys`, `reservation_recovery`, `outbox_events`, `inbox_events`.
5. **`finance_db` (PostgreSQL 17 — `V1..V2`):** `payments`, `refunds`, `payouts`, `payout_items`, `order_snapshots`, `finance_refund_requests`, `outbox_events`, `inbox_events`.

### 3.5. Thiết kế máy trạng thái (State Machine) các thực thể chính
*(Rất ăn điểm với giảng viên J2EE — vẽ sơ đồ chuyển trạng thái dựa trên code thực tế)*
- **Cửa hàng (`StoreStatus`):** `PENDING` → `APPROVED` / `REJECTED`; `APPROVED` ↔ `LOCKED`.
- **Lô túi giải cứu (`BatchStatus`):** `AVAILABLE` ↔ `SOLD_OUT`, chuyển sang `CANCELLED` hoặc `EXPIRED`.
- **Giữ tồn kho (`ReservationStatus`):** `HELD` → `RELEASED` (đã chạy), định hướng đầy đủ `HELD` → `COMMITTED` / `EXPIRED`.
- **Đơn hàng (`OrderStatus` & `PaymentStatus`):**
  - `OrderStatus`: `PENDING_PAYMENT` → `CONFIRMED` / `CANCELLED` / `EXPIRED`; `CONFIRMED` → `COMPLETED` / `CANCELLED` / `NO_SHOW`.
  - `PaymentStatus`: `UNPAID` → `PAID` → `REFUND_PENDING` → `REFUNDED`.
- **Tài chính (`payments`, `refunds`, `payouts`):**
  - Payment: `PENDING` → `SUCCESS` / `FAILED`.
  - Refund: `PENDING` → `COMPLETED`.
  - Payout: `PENDING` → `PAID` / `CANCELLED`.

### 3.6. Thiết kế API REST & Giao tiếp Event-Driven
- **Bảng tổng hợp API Gateway Routes** (`/api/auth/**`, `/api/me/**`, `/api/stores/**`, `/api/batches/**`, `/api/categories/**`, `/api/cart/**`, `/api/orders/**`, `/api/payments/**`, `/api/store/**`, `/api/admin/**`, `/api/chat`, `/api/health`).
- **Bảng ma trận Sự kiện RabbitMQ (`MessagingNames.java`):**
  - Exchange chính: `foodrescue.events` | DLX: `foodrescue.dlx`.
  - Các event chính: `store.status-changed.v1`, `audit.action.v1`, `order.state-changed.v1`, `order.refund-required.v1`, `payment.succeeded.v1`, `payment.failed.v1`, `refund.requested.v1`, `refund.completed.v1`, `catalog.batch-cancelled.v1`.
  - Các cặp Queue / Dead Queue: `identity.store-status`, `identity.audit-events` (`identity.audit-dead`), `order.payment-results` (`*.dead`), `order.refund-status` (`*.dead`), `order.batch-cancelled` (`*.dead`), cùng `finance.order-snapshots` & `finance.refund-required`.
- **Sơ đồ tuần tự (Sequence Diagram) các luồng liên service:**
  1. Tạo đơn hàng (`CreateOrderUseCase` ↔ `store-service` checkout-policy ↔ `catalog-inventory-service` reservation + `ReservationRecoveryWorker`).
  2. Thanh toán VNPay & xác nhận đơn qua IPN (`payment-finance-service` → RabbitMQ `payment.succeeded.v1` → `order-service`).
  3. Hủy đơn / Hủy lô túi & hoàn tiền bù trừ (`BatchCancelledConsumer`, `order.refund-required.v1`, `RefundReconciliation`).

---

## CHƯƠNG 4. HIỆN THỰC HỆ THỐNG

> **Hướng dẫn trình bày:** Với mỗi module trong Chương 4, tập trung giải thích cấu trúc mã nguồn và luồng xử lý bên trong theo 3 ý: *(1) Cấu trúc gói Clean Architecture; (2) Các lớp xử lý tiêu biểu & kỹ thuật nổi bật; (3) Danh sách Endpoint chính*. Toàn bộ **ảnh chụp kết quả giao diện và minh họa chạy thực tế** được tập hợp riêng tại **Chương 5**.

### 4.1. Phân hệ `building-blocks` & `api-gateway`
- **Các thành phần trọng tâm:**
  - Bộ lọc `BearerUserFilter` + `AccessTokenVerifier` + `IdentityStatusClient`: xác thực JWT và kiểm tra trạng thái/phiên bản token từ `identity-service`.
  - `InternalKeyVerifier` & `InternalServiceClient`: bảo vệ và truyền `X-Internal-Key`, `X-Correlation-Id` giữa các service.
  - `SystemHealthController` (`GET /api/health`) gọi `DatabaseHealthController` (`/internal/health/db`) của cả 5 service.
  - **Trợ lý AI Chatbot (`ChatController` — `POST /api/chat`, `GeminiChatService`):** Hỗ trợ multi-turn function calling giới hạn theo phiên khách hàng & tọa độ vị trí.

### 4.2. Phân hệ `identity-service` (Định danh & Nhật ký kiểm toán)
- **Hiện thực nổi bật:**
  - `IdentityController`: đăng ký kèm OTP 6 số, đăng nhập mật khẩu/Google (`/api/auth/google`), liên kết Google (`/api/me/google`), quên mật khẩu OTP, đổi mật khẩu, quản lý hồ sơ & vị trí mặc định (`/api/me`).
  - `AdminUserController`: khóa/mở khóa/đặt lại mật khẩu (tăng `token_version` để thu hồi token cũ ngay lập tức) và tra cứu `audit_logs`.
  - `InternalUserController`: cung cấp `/internal/users/{id}/status`, `/internal/users/count`, quản lý tài khoản nhân viên cửa hàng (`/internal/staff/**`).
  - Lắng nghe `StoreStatusListener` cập nhật `store_status_projection` và `AuditEventListener` ghi nhật ký tập trung.

### 4.3. Phân hệ `store-service` (Cửa hàng, Nhân viên & Đánh giá)
- **Hiện thực nổi bật:**
  - `StoreController`: đăng ký cửa hàng (`multipart/form-data` kèm giấy phép), tìm kiếm công khai (`/api/stores`) và xem chi tiết, đánh giá cửa hàng (kiểm tra điều kiện đơn hàng hoàn tất qua `InternalOrderController`).
  - `StoreStaffController`: chủ cửa hàng tạo/khóa/mở khóa nhân viên thông qua gọi nội bộ `identity-service`.
  - `AdminStoreController`: duyệt/từ chối/khóa/mở khóa, chỉnh tỷ lệ hoa hồng, tải giấy phép; phát sự kiện Outbox `store.status-changed.v1` với cơ chế claim/lease & backoff (`V2__outbox_claim.sql`).
  - `InternalStoreController`: cung cấp `/checkout-policy`, `/payout-account`, `/by-owner/{ownerId}`, `/count`.

### 4.4. Phân hệ `catalog-inventory-service` (Danh mục, Túi giải cứu & Giữ tồn kho)
- **Hiện thực nổi bật:**
  - `CategoryController` & `BatchManagementController`: quản lý danh mục (hỗ trợ `archived_at`), tạo/sửa/hủy lô túi giải cứu, điều chỉnh tồn kho kèm lịch sử bất biến `stock_movements`, soft-delete (`deleted_at`).
  - `PublicBatchController` & `OsrmRouteDistanceAdapter`: tìm kiếm & chi tiết túi công khai, tích hợp OSRM Table API tính quãng đường & thời gian di chuyển lái xe, tự động fallback về khoảng cách đường chim bay (`STRAIGHT_LINE`) khi dịch vụ bản đồ gián đoạn.
  - `ReservationController` (`/internal/reservations`): giữ chỗ và nhả chỗ tồn kho nguyên tử trong PostgreSQL (sắp xếp thứ tự khóa batch tránh deadlock, dùng `pg_advisory_xact_lock`).
  - `StoreStatusConsumer`: đồng bộ `store_status_projection` kèm fallback `/internal/stores/by-owner/{ownerId}`.

### 4.5. Phân hệ `order-service` (Giỏ hàng, Đơn hàng & Nhận hàng)
- **Hiện thực nổi bật:**
  - `CartController` & `OrderController`: quản lý giỏ hàng theo từng cửa hàng; `CreateOrderUseCase` xử lý header `Idempotency-Key`, kiểm tra chính sách cửa hàng, gọi giữ tồn kho và ghi nhận `reservation_recovery` để thu hồi chỗ nếu tạo đơn lỗi giữa chừng (`ReservationRecoveryWorker`).
  - `StorePickupController`: tra cứu đơn qua mã nhận hàng 6 ký tự (`/api/store/pickup/lookup`, `/{code}`) và xác nhận bàn giao (`handover` / `complete`).
  - `OrderSchedulerUseCase`: tự động hủy đơn quá hạn thanh toán và đánh dấu `NO_SHOW` khi quá khung giờ nhận.
  - Các consumer bất đồng bộ: `PaymentResultsConsumer`, `RefundStatusConsumer`, `BatchCancelledConsumer`.

### 4.6. Phân hệ `payment-finance-service` (Thanh toán VNPay, Hoàn tiền & Chi trả)
- **Hiện thực nổi bật:**
  - `FinanceController` & `VnPayGateway`: tạo URL thanh toán VNPay có chữ ký HMAC-SHA512, kiểm tra `Idempotency-Key` và `uq_payment_live_order` (1 giao dịch sống/đơn), xác thực IPN và Return URL, phát event `payment.succeeded.v1` / `payment.failed.v1`.
  - Hoàn tiền & Đối soát: nhận `order.refund-required.v1`, hỗ trợ `RefundReconciliation` (scheduler 30 giây) tạo hoàn tiền bù cho đơn hàng thanh toán muộn khi đơn đã hủy/hết hạn, API hoàn tất hoàn tiền `/api/admin/refunds/{id}/complete`.
  - Chi trả & Báo cáo: tạo kỳ payout (`PESSIMISTIC_WRITE`, lấy tài khoản ngân hàng trực tiếp từ `store-service`), đánh dấu `PAID`/`CANCELLED`, báo cáo doanh thu/sao kê store và đối soát/dashboard Admin.
  - Outbox nâng cao (`V2__finance_workflows.sql`): sử dụng `claim_token` & `claimed_until` tránh 2 instance xuất trùng sự kiện.

### 4.7. Phân hệ Frontend React (`frontend/`)
- Trình bày cấu trúc thư mục (`auth`, `services`, `routes/AppRoutes.jsx`, `layouts`, `pages/customer`, `pages/store`, `pages/admin`, `components/CustomerChatWidget.jsx`).
- Nêu rõ cơ chế `ProtectedRoute`, `RoleRoute`, `AnonymousRoute`, `PasswordChangeRoute` và Interceptor Axios đính kèm Bearer JWT.
- Chú thích rõ nhóm màn hình đã nối Backend (`identityApi.js`, `storeApi.js`, `catalogApi.js`, `chatApi.js`) và nhóm màn hình đang hoàn thiện chuyển đổi từ `src/demo/` sang API thật (`CustomerLanding`, `CustomerOrderFlow`, `DemoPages`, `DemoAdminPage`).

---

## CHƯƠNG 5. KẾT QUẢ SẢN PHẨM (DEMO GIAO DIỆN & VẬN HÀNH HỆ THỐNG)

> **Hướng dẫn sử dụng Chương 5:** Đây là phần **chèn ảnh sản phẩm thực tế** để trình bày với giảng viên/hội đồng. Với mỗi mục dưới đây, nhóm thay khối `[Chèn ảnh ...]` bằng ảnh chụp màn hình lưu trong thư mục (ví dụ `docs/images/...`) và viết 2–3 câu mô tả ngắn luồng người dùng thao tác trên hình đó.
> - **Màn hình đánh dấu `(API thật)`:** Chụp trực tiếp khi chạy Frontend + Gateway + 5 Backend Services.
> - **Màn hình đánh dấu `(UI Demo / Chờ nối API FE)`:** Chụp giao diện React hiện có để minh họa UX, **kèm thêm ảnh chạy Postman/Swagger + dữ liệu DB** ở **Mục 5.4** để chứng minh nghiệp vụ Backend tương ứng đã hoạt động.

### 5.1. Kết quả giao diện phía Khách hàng & Trợ lý AI (`CUSTOMER`)

1. **Đăng nhập, Đăng ký OTP & Quên mật khẩu** *(API thật — `AuthScreen.jsx`, `ForgotPasswordPage.jsx`)*
   - Route: `/login`, `/register`, `/forgot-password`
   - `[Chèn ảnh Hình 5.1: Giao diện Đăng nhập (mật khẩu & Google Sign-In) / Đăng ký xác thực OTP 6 chữ số qua email]`
2. **Hồ sơ cá nhân & Địa chỉ giao/nhận mặc định** *(API thật — `ProfilePage.jsx`, `AddressPage.jsx`, `PasswordPage.jsx`)*
   - Route: `/me`, `/me/address`, `/me/password`
   - `[Chèn ảnh Hình 5.2: Màn hình cập nhật thông tin cá nhân, tọa độ vị trí khách hàng và đổi mật khẩu]`
3. **Trang chủ & Khám phá túi giải cứu theo khoảng cách / ETA** *(Trang chủ `/` dùng `useDemo()`; Danh sách & Chi tiết túi `/batches`, `/batches/:batchId` gọi API thật `catalogApi.js`)*
   - `[Chèn ảnh Hình 5.3: Trang chủ giới thiệu các túi giải cứu nổi bật / mới nhất]`
   - `[Chèn ảnh Hình 5.4: Trang Danh sách & Chi tiết túi giải cứu hiển thị giá gốc, giá giải cứu, khung giờ nhận và khoảng cách / thời gian di chuyển OSRM]`
4. **Tìm kiếm cửa hàng, Bản đồ Leaflet & Đánh giá cửa hàng** *(`StoresPage.jsx` kết hợp `storeApi.js` & dữ liệu mẫu túi tại trang chi tiết)*
   - Route: `/stores`, `/stores/:id`
   - `[Chèn ảnh Hình 5.5: Trang danh sách cửa hàng tích hợp bản đồ Leaflet và trang chi tiết cửa hàng kèm đánh giá]`
5. **Trợ lý AI Chatbot tư vấn khách hàng** *(API thật — `CustomerChatWidget.jsx` gọi `POST /api/chat`)*
   - `[Chèn ảnh Hình 5.6: Widget Chatbot AI gợi ý túi giải cứu theo vị trí và nhu cầu của khách hàng]`
6. **Luồng Giỏ hàng, Đặt đơn, Thanh toán & Đơn hàng của tôi** *(UI hiện dùng `useDemo()` trong `CustomerOrderFlow.jsx` — xem kết quả Backend thật tại Mục 5.4)*
   - Route: `/customer/cart`, `/customer/checkout`, `/customer/payment/:orderId`, `/me/orders`, `/me/orders/:orderId`
   - `[Chèn ảnh Hình 5.7: Giao diện Giỏ hàng, Xác nhận đặt đơn, Màn hình thanh toán QR/VNPay và Danh sách đơn hàng kèm mã pickup]`

### 5.2. Kết quả giao diện phía Chủ cửa hàng & Nhân viên (`STORE_OWNER` / `STORE_STAFF`)

1. **Đăng ký mở cửa hàng & Theo dõi trạng thái duyệt** *(API thật — `StoreRegistrationPage.jsx`, `MyStorePage.jsx`)*
   - Route: `/store/register`, `/me/store`
   - `[Chèn ảnh Hình 5.8: Form đăng ký mở cửa hàng (upload giấy phép kinh doanh) và trạng thái chờ duyệt]`
2. **Quản lý hồ sơ cửa hàng & Tài khoản nhân viên** *(API thật — `StoreProfilePage.jsx`, `StoreStaffPage.jsx`)*
   - Route: `/store/profile`, `/store/staff`
   - `[Chèn ảnh Hình 5.9: Màn hình thông tin ngân hàng chi trả của cửa hàng và danh sách tạo/khóa/mở khóa nhân viên]`
3. **Quản lý danh mục, Lô túi giải cứu & Lịch sử biến động tồn kho** *(API thật — `CatalogCategoriesPage.jsx`, `StoreCatalogPage.jsx`)*
   - Route: `/store/categories`, `/store/batches`
   - `[Chèn ảnh Hình 5.10: Giao diện quản lý danh mục, tạo/cập nhật lô túi giải cứu, điều chỉnh tồn và xem lịch sử stock_movements]`
4. **Xem đánh giá khách hàng** *(API thật — `OwnerReviewsPage.jsx`)*
   - Route: `/store/reviews`
   - `[Chèn ảnh Hình 5.11: Màn hình thống kê và phản hồi/theo dõi đánh giá từ khách hàng]`
5. **Quản lý đơn hàng, Bàn giao qua mã Pickup & Doanh thu cửa hàng** *(UI hiện dùng `useDemo()` trong `DemoPages.jsx` — xem kết quả Backend thật tại Mục 5.4)*
   - Route: `/store/orders`, `/store/pickup`, `/store/revenue`
   - `[Chèn ảnh Hình 5.12: Giao diện xử lý đơn tại cửa hàng, nhập/quét mã pickup bàn giao túi và biểu đồ doanh thu]`

### 5.3. Kết quả giao diện phía Quản trị viên (`ADMIN`)

1. **Quản lý người dùng & Nhật ký kiểm toán hệ thống (`audit_logs`)** *(API thật — `AdminUsersPage.jsx`, `AdminAuditLogsPage.jsx`)*
   - Route: `/admin/users`, `/admin/audit`
   - `[Chèn ảnh Hình 5.13: Giao diện Admin tìm kiếm/khóa/reset mật khẩu người dùng và tra cứu Audit Logs]`
2. **Xét duyệt cửa hàng, Thiết lập hoa hồng & Quản lý danh mục hệ thống** *(API thật — `AdminStoresPage.jsx`, `AdminCatalogPage.jsx`)*
   - Route: `/admin/stores`, `/admin/categories`
   - `[Chèn ảnh Hình 5.14: Giao diện Admin duyệt hồ sơ cửa hàng (xem giấy phép, cập nhật % hoa hồng) và quản lý danh mục]`
3. **Dashboard tổng quan, Đơn hàng, Hoàn tiền, Chi trả Payout & Đối soát** *(UI hiện dùng `useDemo()` trong `DemoAdminPage.jsx` — xem kết quả Backend thật tại Mục 5.4)*
   - Route: `/admin/dashboard`, `/admin/orders`, `/admin/refunds`, `/admin/payouts`, `/admin/finance`
   - `[Chèn ảnh Hình 5.15: Giao diện Dashboard quản trị, quản lý hoàn tiền, tạo/xác nhận kỳ chi trả Payout và bảng đối soát tài chính]`

### 5.4. Kết quả vận hành Backend, API & Hạ tầng phân tán *(Chứng minh thực thi thực tế)*

1. **Kiểm tra sức khỏe toàn hệ thống qua API Gateway (`GET /api/health`)**
   - `[Chèn ảnh Hình 5.16: Response JSON từ GET /api/health xác nhận api-gateway và cả 5 DB (identity, store, catalog, order, finance) ở trạng thái UP]`
2. **Kiểm thử luồng nghiệp vụ Backend Đặt đơn – Giữ tồn kho – VNPay – Hoàn tiền – Payout (Swagger UI / Postman)**
   - Dùng `services/payment-finance-service/finance.postman_collection.json` và Swagger UI từng service (`8082`–`8086`).
   - `[Chèn ảnh Hình 5.17: Kết quả chạy Postman/Swagger tạo đơn POST /api/orders, sinh link VNPay POST /api/payments/vnpay-url, giả lập IPN thành công và tạo kỳ payout]`
3. **Trạng thái Message Broker (RabbitMQ Management `http://localhost:15672`)**
   - `[Chèn ảnh Hình 5.18: Giao diện RabbitMQ hiển thị Exchange foodrescue.events, foodrescue.dlx và các Queue đang tiêu thụ message (identity.store-status, order.payment-results, finance.order-snapshots...)]`
4. **Dữ liệu lưu trữ thực tế trên MySQL & PostgreSQL**
   - `[Chèn ảnh Hình 5.19: Kết quả truy vấn mẫu trong MySQL (orders, outbox_events) và PostgreSQL (rescue_batches, payments, payouts, order_snapshots)]`

---

## CHƯƠNG 6. KIỂM THỬ & TRIỂN KHAI

### 6.1. Chiến lược & Công cụ kiểm thử
- **Unit Test & Slice Test (JUnit 5 + Mockito + MockMvc + MockRestServiceServer):**
  - `api-gateway`: `GeminiChatServiceTest`, `GeminiClientTest`, `CustomerOrderAnalyzerTest`.
  - `building-blocks`: `BearerUserFilterTest`.
  - `identity-service`: Test đăng ký OTP, quên mật khẩu OTP, Google Sign-In, nhân viên, mail SMTP và listener RabbitMQ.
  - `store-service`: Test `InternalStoreControllerTest`, quản lý nhân viên, đọc/duyệt cửa hàng.
  - `catalog-inventory-service`: Test quản lý lô túi, danh mục, tìm kiếm công khai, `OsrmRouteDistanceAdapterTest`, `StoreStatusConsumerTest`.
  - `order-service`: Test giỏ hàng, tạo đơn (`Idempotency-Key`, lỗi giữ chỗ), hủy đơn, phân trang, scheduler và `ReservationRecoveryWorkerTest`.
- **Integration Test với DB & Broker thật (`payment-finance-service`):**
  - `FinanceDatabaseTest`, `FinanceOutboxTest`, `FinanceUseCaseTest`, `VnPayGatewayTest` kiểm thử trên PostgreSQL & RabbitMQ (ràng buộc UNIQUE, `CHECK`, lease outbox, chữ ký HMAC-SHA512 VNPay).
- **Kiểm thử Contract Schema & API:**
  - Script `contracts/validate.py` kiểm tra cấu trúc payload sự kiện.
  - Bộ `services/payment-finance-service/finance.postman_collection.json` (và bổ sung Postman cho các service khác nếu có).
- **[Cần điền khi chạy trước lúc nộp]:** Bảng tổng hợp số lượng test case Pass/Fail khi chạy `mvn test` cho toàn bộ 7 module (`services/pom.xml`), kèm ảnh chụp terminal log pass test.

### 6.2. Đóng gói & Triển khai bằng Docker Compose
- Mô tả cấu hình `docker-compose.yml`:
  - Khởi tạo đồng thời `mysql` (`3307`), `postgres` (`5433`), `rabbitmq` (`5672`, Web UI `15672`), và tùy chọn `mongo` (`27018`, profile `search`).
  - Biến môi trường cần thiết (`.env`: `JWT_SECRET`, `INTERNAL_API_KEY`, `FINANCE_STORE_API_KEY`, `VNPAY_*`, `GOOGLE_CLIENT_ID`, `SMTP_*`, `OSRM_BASE_URL`, `GEMINI_API_KEY`).
  - Scripts hỗ trợ phát triển cục bộ (`scripts/run-service.ps1`, `scripts/restart-services.ps1`, `scripts/run-frontend.ps1`).
- `[Chèn ảnh Hình 6.1: Kết quả lệnh docker compose ps hiển thị toàn bộ container ở trạng thái healthy và log Flyway migration thành công]`

---

## CHƯƠNG 7. KẾT LUẬN & HƯỚNG PHÁT TRIỂN

### 7.1. Kết quả đạt được
- Xây dựng hoàn chỉnh kiến trúc Microservices 5 dịch vụ + API Gateway + thư viện dùng chung theo đúng nguyên lý J2EE / Spring Boot hiện đại và Clean Architecture.
- Giải quyết được các bài toán phân tán thực tế: đa CSDL MySQL/PostgreSQL, truyền sự kiện tin cậy Outbox/Inbox + DLQ, giữ tồn kho nguyên tử tránh overselling, thanh toán VNPay HMAC-SHA512, tự động hoàn tiền/đối soát và chatbot AI hỗ trợ khách hàng.

### 7.2. Những mặt hạn chế & Phần nhóm đang tiếp tục hoàn thiện
*(Ghi rõ thẳng thắn để giảng viên đánh giá cao tính trung thực và khả năng làm chủ hệ thống của nhóm)*
1. **Đồng bộ vòng đời giữ tồn kho (`HELD` → `COMMITTED` / `EXPIRED`):** Hiện `ReservationStatus` đã định nghĩa đủ trạng thái, nhưng luồng xác nhận `COMMITTED` sau thanh toán và job dọn giữ chỗ `EXPIRED` giữa `order-service` và `catalog-inventory-service` đang được hoàn thiện tiếp (do đó quy tắc hủy lô túi đang giữ chỗ vẫn chặn tạm ở trạng thái `HELD`).
2. **Tối ưu Outbox Publisher đồng đều giữa các service:** `store-service` và `payment-finance-service` đã tách transaction khi publish với cơ chế `claim_token` + backoff; `catalog-inventory-service` hiện vẫn cần nâng cấp tương tự để chịu tải cao tốt hơn.
3. **Hoàn thiện ghép Frontend API thật cho luồng Order & Finance:** Hiện các màn hình giỏ hàng/đặt hàng/thanh toán của khách, màn hình xử lý đơn/pickup/doanh thu của cửa hàng và dashboard tài chính Admin vẫn đang chạy qua lớp dữ liệu demo cục bộ (`useDemo()`), cần hoàn tất `orderApi.js` và `financeApi.js`.

### 7.3. Hướng phát triển tương lai
- Mở rộng thêm cổng thanh toán (`MoMoGateway`, `ZaloPayGateway`) dựa trên interface `PaymentGateway` sẵn có (Strategy Pattern).
- Kích hoạt đầy đủ tìm kiếm nâng cao / gợi ý bằng MongoDB (`profile: search` đã cấu hình sẵn trong `docker-compose.yml`) hoặc Elasticsearch.
- Bổ sung thông báo đẩy real-time (WebSocket / Firebase Cloud Messaging) khi sắp hết giờ nhận túi hoặc khi trạng thái đơn thay đổi.
- Triển khai giám sát tập trung (Prometheus, Grafana, Distributed Tracing với OpenTelemetry/Zipkin).

---

## TÀI LIỆU THAM KHẢO
1. Tài liệu chính thức Spring Boot 3.3, Spring Cloud Gateway, Spring Data JPA, Spring AMQP.
2. Chris Richardson — *Microservices Patterns* (Database-per-Service, Transactional Outbox, Saga Choreography).
3. Robert C. Martin — *Clean Architecture: A Craftsman's Guide to Software Structure and Design*.
4. Tài liệu kỹ thuật Cổng thanh toán VNPay Sandbox & Tài liệu OSRM Table API.
5. Tài liệu nội bộ dự án: `contracts/quyet-dinh-tich-hop-v1.md`, `contracts/phan-cong-4-nguoi-theo-service.md`, `services/payment-finance-service/README.md`.

---

## PHỤ LỤC (Checklist chuẩn bị trước ngày nộp & bảo vệ)
- [ ] Tạo thư mục `docs/images/` và chụp đủ bộ ảnh `Hình 5.1` → `Hình 5.19` + `Hình 6.1` theo danh mục Chương 5 & Chương 6.
- [ ] Chạy toàn bộ `mvn test` tại thư mục `services/` và chụp ảnh kết quả log từng module đưa vào Chương 6.
- [ ] Xuất sơ đồ ERD trực tiếp từ MySQL Workbench (3 DB) và DBeaver/pgAdmin (2 DB) để tránh vẽ tay sai tên cột.
- [ ] Chạy thử 1 kịch bản End-to-End bằng Postman hoặc Swagger UI (tạo cửa hàng → duyệt → tạo túi → đặt đơn → tạo link VNPay / IPN → pickup → payout) để làm bộ ảnh minh họa Chương 5 (`Hình 5.17`).
- [ ] Cập nhật lại Bảng hiện trạng ở Chương 1, chú thích ở Chương 5 và Mục 7.2 ngay trước ngày nộp nếu nhóm đã kịp ghép thêm FE Order/Finance hoặc luồng `COMMITTED`/`EXPIRED`.
