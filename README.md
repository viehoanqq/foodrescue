<div align="center">

# FoodRescue

### Nền tảng giải cứu thực phẩm cuối ngày

Đặt trước những túi thực phẩm còn ngon từ các cửa hàng địa phương — giảm lãng phí, tiết kiệm chi phí.

[![GitHub Actions CI](https://github.com/viehoanqq/foodrescue/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/viehoanqq/foodrescue/actions/workflows/ci.yml)
[![Java 17](https://img.shields.io/badge/Java-17-orange?logo=openjdk)](https://www.oracle.com/java/technologies/javase/jdk17-archive-downloads.html)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-149eca?logo=react)](https://react.dev/)
[![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)
[![GitHub stars](https://img.shields.io/github/stars/viehoanqq/foodrescue?style=social)](https://github.com/viehoanqq/foodrescue)

[![Mở bản demo](https://img.shields.io/badge/Live%20Demo-SGU%20FoodRescue-6C47FF?style=for-the-badge&logo=vercel)](https://sgu-foodrescue.vercel.app)

</div>

## Giới thiệu

FoodRescue kết nối khách hàng với cửa hàng để đặt trước thực phẩm cuối ngày. Dự án gồm frontend React và backend Spring Boot theo kiến trúc microservices. Đăng nhập và quản lý tài khoản dùng backend; một số màn hình nghiệp vụ hiện dùng dữ liệu demo lưu trên trình duyệt.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Frontend | React 18, Vite, Ant Design |
| Backend | Java 17, Spring Boot 3.3, Spring Cloud Gateway |
| Database | MySQL 8.4, PostgreSQL 17, Flyway |
| Message broker | RabbitMQ |
| Build | Maven, npm, Docker Compose |

Mỗi service nghiệp vụ sở hữu database riêng:

| Service | Database |
|---|---|
| Identity | MySQL `identity_db` |
| Store | MySQL `store_db` |
| Catalog & Inventory | PostgreSQL `catalog_db` |
| Order | MySQL `order_db` |
| Payment & Finance | PostgreSQL `finance_db` |

## Chạy nhanh trên Windows

Cài Docker Desktop, JDK 17, Maven và Node.js **20.19+** (hoặc **22.12+**). Mở PowerShell tại thư mục dự án:

```powershell
Copy-Item .env.example .env   # chỉ chạy lần đầu
powershell -ExecutionPolicy Bypass -File scripts/restart-services.ps1
```

Script khởi động database và RabbitMQ bằng Docker, build backend, rồi mở các service cùng frontend trong terminal riêng. Đợi các service khởi động xong, sau đó mở:

- Web: <http://localhost:5173>
- API health: <http://localhost:8080/api/health>
- RabbitMQ: <http://localhost:15672>

Giữ các cửa sổ terminal mở khi sử dụng. Nếu đã có `.env`, bỏ qua lệnh `Copy-Item` để tránh ghi đè cấu hình.

### Chạy từng Spring Boot service

Nếu muốn xem log riêng và tự bật từng ứng dụng, giữ database/message broker trong Docker. Tại thư mục gốc, tạo `.env` nếu chưa có rồi chạy:

```powershell
docker compose --env-file .env up -d --wait mysql postgres rabbitmq
mvn -f services/building-blocks/pom.xml install -DskipTests
```

Mở một PowerShell riêng cho từng lệnh backend, theo thứ tự:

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

Flyway tự tạo schema khi mỗi service kết nối database lần đầu. Frontend gọi Gateway qua proxy local; không cần cấu hình domain API production.

## Tài khoản demo local

Khi `SEED_ACCOUNTS_ENABLED=true` trong `.env`, Identity tạo tài khoản mẫu nếu email chưa có:

| Vai trò | Email | Mật khẩu | Trang đăng nhập |
|---|---|---|---|
| Quản trị viên | `admin@gmail.com` | `12345678` | `/admin/login` |
| Chủ cửa hàng | `owner@gmail.com` | `12345678` | `/store/login` |

Đăng ký bằng email cần cấu hình SMTP. Google OAuth và VNPay cũng cần thông tin cấu hình riêng; không cần các cấu hình này để chạy ứng dụng local cơ bản.

## API & tài liệu

Các service có Swagger UI riêng sau khi khởi động:

| Service | Swagger UI |
|---|---|
| Identity | <http://localhost:8082/swagger-ui.html> |
| Store | <http://localhost:8083/swagger-ui.html> |
| Catalog & Inventory | <http://localhost:8084/swagger-ui.html> |
| Order | <http://localhost:8085/swagger-ui.html> |
| Payment & Finance | <http://localhost:8086/swagger-ui.html> |

- [Kiến trúc hệ thống](docs/KienTruc_Microservices_Outbox_RabbitMQ.md)

## Cấu trúc chính

```text
frontend/       Giao diện React
services/       API Gateway và các Spring Boot service
docker/         Cấu hình khởi tạo database, RabbitMQ
scripts/        Script chạy local
docker-compose.yml
.env.example
```
