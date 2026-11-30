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

## Chạy trên Windows

Cài **Docker Desktop**, **JDK 17**, **Maven**, **Node.js** và **npm**. Trong thư mục gốc của repository:

```powershell
Copy-Item .env.example .env
powershell -ExecutionPolicy Bypass -File scripts/restart-services.ps1
```

Chỉnh các mật khẩu và secret trong `.env` theo máy local. Script bật MySQL, PostgreSQL, RabbitMQ bằng Docker, build các service và mở terminal riêng cho từng service, API Gateway và frontend. Chạy lại cùng lệnh để khởi động lại. Nếu Docker volume đã được tạo trước đó, mật khẩu DB/RabbitMQ trong `.env` phải khớp với tài khoản trong volume.

Để đăng ký khách hàng bằng email, cấu hình `SMTP_USERNAME`, `SMTP_PASSWORD` và `OTP_SECRET` (ít nhất 32 ký tự) trong `.env`. Sau khi khách điền thông tin tại `/register`, Identity gửi mã 6 chữ số qua SMTP; khách nhập mã ở bước tiếp theo để tạo tài khoản. Mã có hiệu lực 10 phút và chỉ dùng một lần.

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

Nếu muốn chạy backend bằng Docker Compose:

```powershell
docker compose --env-file .env --profile services --profile gateway up -d --build
```

Compose không chạy frontend. Mở thêm terminal:

```powershell
cd frontend
npm ci
npm run dev
```

## Local trên macOS với URL ngrok cố định

Cài ngrok (`brew install ngrok`), đăng nhập [ngrok Dashboard](https://dashboard.ngrok.com/get-started/your-authtoken)
và chạy `ngrok config add-authtoken TOKEN_CUA_BAN` một lần trên máy. Không đưa token vào Git hoặc gửi lên chat.
Ngrok dùng dev domain cố định của tài khoản; xem [tài liệu domain](https://ngrok.com/docs/gateway/domains/index).

Mở Docker Desktop, cấu hình `.env` rồi chạy tại thư mục gốc:

```bash
bash scripts/start-local.sh
python3 scripts/local-payments.py status
```

Lệnh khởi động chạy nền: build/bật backend bằng Compose, chạy frontend riêng ở cổng 5174,
và mở một tunnel ngrok tới frontend. Vite chuyển tiếp `/api` và `/uploads` tới gateway 8080.
Chỉ hostname được ngrok cấp được thêm vào danh sách host của Vite; không bật cho phép mọi hostname.
Frontend cũ ở 5173 có thể tiếp tục chạy độc lập.

Khi trạng thái là `running`, dùng `url` làm địa chỉ website. IPN là `<url>/api/payments/vnpay/ipn`;
đăng ký URL này với VNPay một lần cho merchant đang sử dụng. Script không thay cấu hình trên hệ thống VNPay.
Script tự cập nhật `VNPAY_RETURN_URL=<url>/payment/result` trong `.env` trước khi Compose nạp cấu hình.
Đơn/payment link đã tạo trước đó vẫn giữ Return URL và chữ ký cũ.

Xem log khởi động tại `scripts/.runtime/payments/launcher.log`; log riêng có tên `frontend.log` và `ngrok.log`.
Nếu khởi động báo lỗi, xem log, xử lý nguyên nhân rồi chạy lại lệnh bật. Cổng 4040 và 5174 phải đang trống.
Nếu chưa đủ cấu hình VNPay, kiểm tra IPN sẽ báo lỗi thay vì công bố trạng thái sẵn sàng.

Tắt các tiến trình do script quản lý và dừng container dự án, giữ nguyên database/volume:

```bash
bash scripts/stop-local.sh
```

URL vẫn cố định khi chạy lại cùng tài khoản ngrok. Máy phải đang bật và có mạng để nhận IPN;
cách này không thay thế server chạy thường trực. Ngrok miễn phí có giới hạn sử dụng.
Chỉ dừng các tunnel Cloudflare cũ sau khi IPN mới đã được đăng ký và kiểm thử thành công.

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
