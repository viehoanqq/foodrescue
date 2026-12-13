# FoodRescue

FoodRescue là nền tảng đặt **túi thực phẩm cuối ngày** từ các cửa hàng địa phương. Khách hàng tìm túi phù hợp, đặt trước và đến nhận trong khung giờ của cửa hàng. Chủ cửa hàng quản lý túi, đơn hàng và doanh thu; quản trị viên quản lý tài khoản, cửa hàng và hoạt động tài chính.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Frontend | React 18, Vite, React Router, Ant Design, Axios |
| Backend | Java 17, Spring Boot 3.3, Spring Cloud Gateway, Spring Data JPA/JDBC |
| Cơ sở dữ liệu | MySQL 8.4, PostgreSQL 17, Flyway migration |
| Giao tiếp | REST nội bộ, RabbitMQ, Outbox/Inbox |
| Môi trường chạy | Docker Compose, Maven, npm |

Hệ thống có **5 service nghiệp vụ**, mỗi service sở hữu một database logic:

| Service | Database | Miền chức năng |
|---|---|---|
| `identity-service` | MySQL `identity_db` | Tài khoản, đăng nhập, phân quyền, nhật ký thao tác |
| `store-service` | MySQL `store_db` | Cửa hàng, nhân viên, đánh giá |
| `catalog-inventory-service` | PostgreSQL `catalog_db` | Danh mục, túi giải cứu, tồn kho |
| `order-service` | MySQL `order_db` | Giỏ hàng, đơn hàng, mã nhận hàng |
| `payment-finance-service` | PostgreSQL `finance_db` | Thanh toán, hoàn tiền, chi trả, thống kê |

`api-gateway` là điểm vào API; `building-blocks` chứa các cơ chế Java dùng chung giữa service. Frontend hiện có dữ liệu mẫu trong trình duyệt để xem và thao tác các trang nghiệp vụ; đăng nhập và quản lý tài khoản dùng `identity-service`.

## Chạy local trên Windows

Cài **Docker Desktop**, **JDK 17**, **Maven** và **Node.js 20.19+** (hoặc 22.12+). Mở PowerShell tại thư mục gốc của repository:

```powershell
Copy-Item .env.example .env
powershell -ExecutionPolicy Bypass -File scripts/restart-services.ps1
```

Lệnh đầu chỉ cần chạy một lần để tạo `.env`. Có thể giữ các giá trị local mẫu trong file này khi chạy trên máy cá nhân; không dùng chúng cho môi trường public và không commit `.env`. Script `restart-services.ps1` bật MySQL, PostgreSQL, RabbitMQ bằng Docker, build backend rồi mở terminal riêng cho 5 service, API Gateway và frontend. Giữ các terminal này mở trong lúc dùng ứng dụng; chờ các service khởi động xong rồi kiểm tra `http://localhost:8080/api/health` báo `UP` và mở `http://localhost:5173`.

Frontend gọi API qua Vite proxy tại `/api`, proxy này chuyển tiếp đến Gateway ở `http://localhost:8080`. Vì vậy chạy local không cần `api.hoangnv.id.vn`, domain public hay cấu hình `VITE_API_URL`. Các database/schema được Flyway tạo tự động khi service khởi động; không cần import các file dump để chạy mới. Chỉ dùng dump nếu cần khôi phục dữ liệu đã xuất từ máy khác.

Nếu Docker volume đã được tạo trước đó, mật khẩu DB/RabbitMQ trong `.env` phải khớp với tài khoản đã khởi tạo trong volume. Để dừng, nhấn `Ctrl+C` trong các terminal service/frontend; có thể dừng các container nền bằng `docker compose --env-file .env stop` (dữ liệu trong volume vẫn được giữ).

Đăng nhập bằng các tài khoản mẫu bên dưới hoạt động local mà không cần SMTP, Google OAuth hay VNPay. Để thử đăng ký/đặt lại mật khẩu qua email, cấu hình `SMTP_USERNAME`, `SMTP_PASSWORD` và `OTP_SECRET` (ít nhất 32 ký tự) trong `.env`. Để email thông báo chứa link mở được ngay trên máy đang chạy, đặt `FRONTEND_URL=http://localhost:5173`. Sau khi khách điền thông tin tại `/register`, Identity gửi mã 6 chữ số qua SMTP; khách nhập mã ở bước tiếp theo để tạo tài khoản. Mã có hiệu lực 10 phút và chỉ dùng một lần.

`FINANCE_STORE_API_KEY` là khóa riêng để Finance đọc tài khoản nhận tiền từ Store; đặt khác `INTERNAL_API_KEY`. Các API `/internal/stores/**` không được định tuyến qua Gateway.

| Địa chỉ | Nội dung |
|---|---|
| `http://localhost:5173` | Giao diện web |
| `http://localhost:8080` | API Gateway |
| `http://localhost:8080/api/health` | Kiểm tra 5 service và DB |
| `http://localhost:15672` | RabbitMQ Management |

## Swagger UI

Sau khi các service khởi động, mở Swagger UI trực tiếp trên cổng của từng service:

| Service | Swagger UI | OpenAPI JSON |
|---|---|---|
| Identity | `http://localhost:8082/swagger-ui.html` | `http://localhost:8082/v3/api-docs` |
| Store | `http://localhost:8083/swagger-ui.html` | `http://localhost:8083/v3/api-docs` |
| Catalog & Inventory | `http://localhost:8084/swagger-ui.html` | `http://localhost:8084/v3/api-docs` |
| Order | `http://localhost:8085/swagger-ui.html` | `http://localhost:8085/v3/api-docs` |
| Payment & Finance | `http://localhost:8086/swagger-ui.html` | `http://localhost:8086/v3/api-docs` |

Swagger hiển thị các endpoint **đã có trong code** của từng service. Gọi `/api/auth/login` ở Identity lấy JWT rồi bấm **Authorize** trong Swagger của service cần thử và nhập token. API `/internal/**` yêu cầu `X-Internal-Key` khi endpoint có khai báo header này; chỉ dùng để thử tích hợp giữa các service trong môi trường local. Swagger không đi qua API Gateway.

Các API `/api/**` có Bearer token ở Store, Catalog, Order và Finance xác minh chữ ký/hạn token rồi gọi Identity lấy `status`, `role`, `tokenVersion`, `mustChangePassword` và `fullName` hiện tại. Nếu Identity không sẵn sàng, API cần đăng nhập trả 503. Quyền sở hữu store/order vẫn do service chứa dữ liệu kiểm tra. Frontend gửi JWT qua Gateway; Gateway đã khai báo route cho cả 5 service. Sau khi Identity đổi cách ký cố định sang HS256, hãy đăng nhập lại để lấy token mới.

## Chạy từng service local, database bằng Docker

Tạo `.env` từ `.env.example` nếu chưa có. Ở PowerShell tại thư mục gốc, bật database/message broker và cài module dùng chung:

```powershell
docker compose --env-file .env up -d --wait mysql postgres rabbitmq
mvn -f services/building-blocks/pom.xml install -DskipTests
```

Mở **mỗi lệnh trong một terminal riêng**, theo thứ tự. Các lệnh Maven chạy từng ứng dụng Spring Boot trực tiếp trên máy:

```powershell
mvn -f services/identity-service/pom.xml spring-boot:run
mvn -f services/store-service/pom.xml spring-boot:run
mvn -f services/catalog-inventory-service/pom.xml spring-boot:run
mvn -f services/order-service/pom.xml spring-boot:run
mvn -f services/payment-finance-service/pom.xml spring-boot:run
mvn -f services/api-gateway/pom.xml spring-boot:run
```

Mở terminal khác để chạy frontend:

```powershell
cd frontend
npm ci
npm run dev
```

Truy cập `http://localhost:5173`; kiểm tra backend tại `http://localhost:8080/api/health`. Nhấn `Ctrl+C` trong các terminal để dừng ứng dụng.

## Tài khoản mẫu

Khi `SEED_ACCOUNTS_ENABLED=true` trong `.env`, `identity-service` tạo tài khoản mẫu lúc khởi động nếu email chưa tồn tại. Giá trị trong `.env.example`:

| Vai trò | Email | Mật khẩu | Trang đăng nhập |
|---|---|---|---|
| Quản trị viên | `admin@gmail.com` | `12345678` | `/admin/login` |
| Chủ cửa hàng | `owner@gmail.com` | `12345678` | `/store/login` |

Khách hàng có thể đăng ký tại `/register`. Tài khoản mẫu đã tồn tại sẽ không bị đặt lại mật khẩu khi khởi động lại. Không có tài khoản nhân viên mẫu; trang quản lý nhân viên hiện dùng dữ liệu demo trong trình duyệt.

## Cây thư mục

```text
foodrescue/
├── frontend/                         # React, trang, route, dữ liệu mẫu
│   └── src/
│       ├── auth/                     # Phiên đăng nhập
│       ├── demo/                     # Dữ liệu nghiệp vụ mẫu
│       ├── layouts/                  # Bố cục chung
│       ├── pages/                    # Trang khách, cửa hàng, admin
│       ├── routes/                   # React Router và bảo vệ route
│       └── services/                 # HTTP client và identity API
├── services/
│   ├── api-gateway/
│   ├── building-blocks/
│   ├── identity-service/
│   ├── store-service/
│   ├── catalog-inventory-service/
│   ├── order-service/
│   └── payment-finance-service/
├── contracts/                        # Hợp đồng HTTP, event, DB và phân công
├── docs/                             # Kiến trúc và hướng dẫn Docker
├── docker/                           # Khởi tạo database
├── scripts/                          # Script chạy local
├── docker-compose.yml
└── .env.example
```

Chi tiết: [kiến trúc hệ thống](https://github.com/viehoanqq/foodrescue/blob/main/docs/KienTruc_Microservices_Outbox_RabbitMQ.md)
