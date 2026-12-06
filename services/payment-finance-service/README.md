# Payment & Finance — phần việc người D

Service Java 17/Spring Boot, Spring Data JPA/Hibernate, PostgreSQL `finance_db`, cổng `8086`. Hợp đồng tích hợp: [`contracts/quyet-dinh-tich-hop-v1.md`](../../contracts/quyet-dinh-tich-hop-v1.md). Swagger: `http://localhost:8086/swagger-ui.html`.

## Truy cập dữ liệu bằng JPA

- `JpaFinanceLedger` sử dụng `PaymentRepository`, `RefundRepository`, `PayoutRepository`, `PayoutItemRepository` cho CRUD nghiệp vụ. Entity chứa đầy đủ các cột idempotency và aggregate version của V2.
- Consumer snapshot sử dụng `OrderSnapshotRepository`, chỉ ghi khi version mới hơn; khóa theo order giữ an toàn khi snapshot đầu tiên chưa tồn tại.
- Xác nhận refund/payout dùng `PESSIMISTIC_WRITE`. Các transaction nghiệp vụ dùng Spring `@Transactional` với `JpaTransactionManager`.
- `JpaFinanceReports` và `JpaFinanceQueries` dùng native query qua `EntityManager` cho báo cáo tổng hợp, PostgreSQL advisory lock, Inbox dedup và Outbox claim/retry. Mã production không dùng `JdbcTemplate`; test dùng JDBC để tạo/kiểm tra dữ liệu độc lập với JPA.
- Flyway quản lý schema; Hibernate dùng `ddl-auto: validate`, không tự sửa schema.

## Chức năng

- Tạo URL VNPay đồng bộ từ payment intent của Order; không tin số tiền/customerId do trình duyệt gửi. Một attempt PENDING/SUCCESS mỗi đơn. Cùng customer và `Idempotency-Key` trả URL đã lưu; key khác chỉ tạo attempt sau khi attempt trước FAILED. Key đã dùng cho đơn khác trả 409. PENDING hết hạn được đưa vào QueryDR để xác minh; không tự đánh dấu FAILED theo thời gian hoặc khi không tìm thấy giao dịch. Link hết hạn trả 409 thay vì trả URL không còn dùng được.
- IPN xác minh HMAC-SHA512, merchant, mã giao dịch, số tiền và cả hai mã kết quả. IPN lặp trả `RspCode=02`; sai chữ ký `97`, không tìm thấy `01`, sai tiền `04`. Return mặc định chỉ đọc trạng thái. Với test local/sandbox, `VNPAY_RETURN_CONFIRMS_PAYMENT=true` cho phép một Return thành công có chữ ký hợp lệ đi qua cùng luồng ghi payment/event như IPN; chỉ bật trong môi trường test.
- Consumer snapshot UPSERT theo version; consumer refund ghi Inbox, yêu cầu hoàn bền và Outbox trong transaction. Yêu cầu hoàn đến trước IPN được giữ lại; job đối soát mỗi 30 giây xử lý payment SUCCESS có đơn CANCELLED/EXPIRED nhưng chưa có refund.
- Admin xác nhận hoàn thủ công bằng mã giao dịch. Tạo/chi/hủy payout có snapshot ngân hàng, khóa cạnh tranh và unique active payout item. Chỉ chọn COMPLETED/NO_SHOW có payment SUCCESS đúng tiền, không có refund/yêu cầu refund. Payout PAID không thể hủy.
- Doanh thu theo ngày, sao kê, danh sách giao dịch, dashboard và công thức đối soát. Doanh thu tính theo ngày chốt đơn; đối soát là số lũy kế, có thể tạm chênh lệch khi event chưa tới. Dashboard hiện trả tổng/biểu đồ đơn đã chốt và count Identity/Store; chưa có số túi vì projection chỉ giữ header.
- Outbox PostgreSQL claim có lease, publish persistent JSON, đợi confirm và kiểm tra returned message trước khi đánh dấu. Lỗi được retry với backoff tối đa 300 giây. Consumer retry 4 lần rồi DLQ.

## Chạy và cấu hình

Từ repository root:

```sh
mvn -B -f services/pom.xml -pl payment-finance-service -am verify
cp .env.example .env # chỉ khi chưa có .env
# Điền cấu hình trong .env trước khi chạy:
docker compose --env-file .env --profile services --profile gateway up -d --build
```

Các biến: `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `VNPAY_RETURN_URL` (mặc định `http://localhost:5173/payment/result`), `VNPAY_RETURN_CONFIRMS_PAYMENT` (mặc định `false`; chỉ bật cho test local/sandbox), `JWT_SECRET`, `INTERNAL_API_KEY`, `FINANCE_STORE_API_KEY`. Finance dùng khóa riêng để đọc payout account; không dùng khóa nội bộ thường cho endpoint này. Compose đã truyền các cấu hình cần thiết. Chạy ngoài Docker phải đặt thêm `DB_URL/DB_USERNAME/DB_PASSWORD`, `RABBITMQ_HOST/PORT/USER/PASSWORD`, `ORDER_SERVICE_URL`, `STORE_SERVICE_URL`, `IDENTITY_SERVICE_URL`.

Đăng ký IPN HTTPS có thể được VNPay truy cập tại `/api/payments/vnpay/ipn` qua Gateway. Nếu tài khoản sandbox không cấu hình được IPN, có thể bật `VNPAY_RETURN_CONFIRMS_PAYMENT=true` để test bằng Return đã ký; không bật trong production vì Return phụ thuộc trình duyệt quay về. Không có merchant credentials thì tạo URL trả 503. Hướng dẫn chính thức: https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html.

Flyway V2 giữ nguyên V1, thêm idempotency/version, yêu cầu refund và lease. Nếu DB cũ có nhiều payment PENDING/SUCCESS cùng order, cần đối soát các bản ghi đó trước khi áp unique index; migration không tự xóa dữ liệu tiền.

## API bàn giao

API public qua Gateway `http://localhost:8080`; `/internal/**` gọi trực tiếp service. Bearer token được xác minh và kiểm tra trạng thái hiện hành với Identity. Chủ cửa hàng được xác định qua Store profile bằng token, không lấy `storeId` của chủ từ query/body.

| Quyền | Endpoint | Đầu vào |
|---|---|---|
| CUSTOMER | `POST /api/payments/vnpay-url` | `{ "orderId": 1 }`, `Idempotency-Key` |
| CUSTOMER | `POST /api/payments/create-url` | Alias tương thích của `/api/payments/vnpay-url`, cùng body và cơ chế idempotency |
| Public | `GET /api/payments/vnpay/ipn` | Tham số VNPay có chữ ký |
| Public | `GET /api/payments/vnpay/return` | Tham số VNPay có chữ ký; chỉ đọc mặc định, có thể xác nhận success khi bật cờ sandbox |
| ADMIN | `GET /api/admin/refunds`, `/{id}` | Danh sách có `status`, `page`, `size`; chi tiết có giao dịch VNPay gốc |
| ADMIN | `POST /api/admin/refunds/{id}/complete` | `{ "gatewayRef": "REFUND-001" }` |
| ADMIN | `GET /api/admin/payouts`, `/{id}` | Lọc `storeId`, `status`, `page`, `size` |
| ADMIN | `POST /api/admin/payouts` | `{ "storeId": 1, "from": "2026-11-01", "to": "2026-11-27" }`, `Idempotency-Key` |
| ADMIN | `POST /api/admin/payouts/{id}/paid` | `{ "transferRef": "BANK-001" }` |
| ADMIN | `POST /api/admin/payouts/{id}/cancel` | Không body |
| STORE_OWNER | `GET /api/store/revenue`, `/api/store/statement` | `from`, `to`; statement thêm `page`, `size` |
| STORE_OWNER | `GET /api/store/payouts`, `/{id}` | Danh sách có `status`, `page`, `size` |
| STORE_OWNER | `POST /api/store/payouts/request` | `{ "from": "2026-11-01", "to": "2026-11-27" }`, `Idempotency-Key`; cửa hàng lấy từ token qua Store profile |
| ADMIN | `GET /api/admin/finance/reconciliation` | Số lũy kế, các khoản và `difference` |
| ADMIN | `GET /api/admin/finance/payments` | `status`, `page`, `size` |
| ADMIN | `GET /api/admin/dashboard` | `from`, `to` |
| Internal | `GET /internal/payments/orders/{orderId}/status` | `X-Internal-Key` |

Danh sách trả `{items,total,page,size}`, page từ 0, size 1–100. Ngày `from/to` gồm cả hai đầu. Số tài khoản trong response payout được che, bản đầy đủ chỉ lưu trong DB Finance. API ghi tiền phát audit; không có API tự tạo refund từ dashboard.

Yêu cầu chi trả của chủ cửa hàng tạo kỳ `PENDING` bằng cùng luồng tính tiền, snapshot ngân hàng và chống
trùng đơn của Admin. Body không nhận `storeId`, số tiền hoặc thông tin ngân hàng. Cùng actor/key và kỳ
trả lại payout đã tạo; dùng lại key cho kỳ khác trả 409. Chỉ Admin được xác nhận `PAID` hoặc hủy kỳ.
Nếu không còn đơn đủ điều kiện, API trả 409 `PAYOUT_ORDER_ALREADY_USED` theo luồng payout hiện hành.
`/api/payments/vnpay-url` là path chính trong hợp đồng V1; `/api/payments/create-url` hỗ trợ bảng API cũ.

## Message và tích hợp

- `finance.order-snapshots` nhận `order.state-changed.v1`.
- `finance.refund-required` nhận `order.refund-required.v1`.
- DLQ: `<queue>.dead`, direct exchange `foodrescue.dlx`. Kiểm tra DLQ và sửa nguyên nhân trước khi replay; giữ nguyên `eventId` khi replay.
- Phát `payment.succeeded/failed.v1`, `refund.requested/completed.v1`, `audit.action.v1`. Người C cần bật `order.payment-results` và `order.refund-status`; Identity nhận audit. Không chuyển SQL của Finance sang building-blocks.
- Người A cung cấp payout account/count và Store profile. Người C cung cấp payment intent, snapshot có version và refund-required. Không truy cập DB của A/C.
- Frontend khách hàng dùng API thật cho giỏ hàng, tạo đơn, thanh toán VNPay, danh sách/chi tiết và hủy đơn. Các trang doanh thu/refund/payout quản trị vẫn còn demo. Trạng thái SUCCESS ở payment chỉ xuất hiện sau IPN hoặc QueryDR đã xác minh; Order cập nhật bất đồng bộ.

## Frontend thanh toán

- Từ `/batches/{id}`, khách hàng thêm túi vào giỏ backend và đặt đơn. `POST /api/orders` không có body; tổng tiền và ID đơn lấy từ Order.
- `/customer/payment/{orderId}` gọi Finance với `{orderId}` và `Idempotency-Key`, sau đó chuyển trình duyệt sang `paymentUrl`. Khóa được giữ trong session theo khách/đơn khi mất mạng hoặc tải lại trang. Giao dịch đã FAILED cho phép đổi khóa ở lần thử tiếp theo.
- `/payment/result` chuyển nguyên tham số callback sang API Return để backend xác minh. Trang không tự tin `vnp_ResponseCode` trong URL và không gửi token người dùng tới API Return công khai. Backend mặc định chỉ đọc; trong sandbox có thể bật `VNPAY_RETURN_CONFIRMS_PAYMENT=true` để ghi nhận callback Return thành công đã ký.
- Nếu IPN chưa đến, trang đọc lại kết quả tối đa 10 lần, cách nhau 3 giây; sau đó khách có thể bấm kiểm tra lại. Mã nhận hàng lấy từ API Order khi đơn CONFIRMED/PAID.
- Đơn tạo từ dữ liệu demo cũ trong trình duyệt không được dùng để tạo thanh toán thật. Không đồng bộ các đơn đó lên server.

Để kiểm thử với VNPay sandbox, cấu hình `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `VNPAY_RETURN_URL=http://localhost:5173/payment/result` và endpoint IPN công khai trỏ tới `/api/payments/vnpay/ipn` trên Gateway theo cấu hình merchant. Không đưa hash secret vào biến `VITE_*`. Chạy lại container Finance sau khi thay cấu hình.

Kiểm tra thủ công: tạo đơn từ túi đang bán; thử mất mạng khi tạo đơn/link rồi gửi lại cùng yêu cầu; hoàn tất/hủy thanh toán trên sandbox; quay về trước khi IPN tới; mở callback thiếu/sai chữ ký; kiểm tra danh sách đơn và mã nhận hàng. Return chỉ đọc mặc định; trong sandbox có thể xác nhận Return thành công đã ký. IPN vẫn là kênh xác nhận ưu tiên; QueryDR khôi phục kết quả bị thiếu sau khi giao dịch quá hạn.

## Đối soát payment PENDING quá hạn

Triển khai theo [QueryDR chính thức của VNPay](https://sandbox.vnpayment.vn/apis/docs/truy-van-hoan-tien/querydr%26refund.html).
Đây là truy vấn kết quả, không phải yêu cầu thu tiền mới. `vnp_ResponseCode=00` xác nhận truy vấn thành công;
trạng thái tiền được đọc riêng từ `vnp_TransactionStatus`.

### Cấu hình và lịch chạy

- Đặt `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `VNPAY_QUERY_IP` bằng thông tin merchant. IP phải là IP máy chủ
  được merchant cho phép gọi API. Thiếu một trong ba biến thì job không tiêu thụ lượt thử, API admin trả 503.
- `VNPAY_QUERY_URL` mặc định là sandbox. Khi triển khai thật, dùng endpoint do VNPay cấp cho merchant của bạn.
- `PAYMENT_RECONCILIATION_ENABLED=false` tắt job tự động; admin vẫn có thể yêu cầu truy vấn khi đã cấu hình đầy đủ.
- Mặc định quét mỗi 30 giây, tối đa 20 giao dịch/lượt. Chỉ chọn payment PENDING đã hết hạn thêm 120 giây
  để IPN có thời gian đến. Cấu hình tại `finance.payment-reconciliation` trong `application.yml`.
- Hỏi lại sau 1, 2, 4, 8, 16 phút, rồi tối đa 30 phút/lần. Sau 12 lượt chưa có kết luận, giữ tiền PENDING và
  chuyển `MANUAL_REVIEW`; job không tiếp tục tự hỏi. Admin có thể hỏi lại sau cooldown ít nhất 60 giây.
- Claim từng giao dịch bằng PostgreSQL row lock/SKIP LOCKED và lease 60 giây. Worker chết sẽ được thay thế;
  kết quả của lease cũ không được ghi đè. Sắp theo thời điểm đến hạn để giao dịch retry không bị bỏ đói.
  Scheduler có 3 thread để truy vấn chậm không chặn Outbox/refund. HTTP timeout kết nối 2 giây, đọc 5 giây, không nằm trong DB transaction.

### Quyết định trạng thái

| Kết quả đã xác minh | Xử lý |
|---|---|
| Query API `00`, giao dịch `00` | Ghi SUCCESS và Outbox `payment.succeeded.v1` như IPN |
| Query API `00`, giao dịch `02` | Ghi FAILED và Outbox `payment.failed.v1`; cho tạo attempt mới nếu Order vẫn cho thanh toán |
| Giao dịch `01`, Query `91`/`94`/lỗi API, timeout | Giữ PENDING, backoff rồi truy vấn lại |
| Sai chữ ký/merchant/ref/amount, giao dịch đảo `04`, nghi ngờ `07`, trạng thái không hỗ trợ | Giữ PENDING, chuyển MANUAL_REVIEW |
| IPN đến khi QueryDR đang chạy | Kết quả đã commit của IPN được giữ; kết quả query muộn đánh dấu SUPERSEDED |
| Kết quả cuối mâu thuẫn với payment đã kết thúc | Không âm thầm đổi tiền; ghi MANUAL_REVIEW/audit và chặn tạo attempt/payout mới cho đơn |

Mỗi phản hồi phải vượt qua HMAC-SHA512 theo định dạng QueryDR, merchant, ref, loại thanh toán và số tiền trước
khi kết luận. QueryDR dùng `gateway_create_date` đúng giá trị đã gửi trong PAY URL, không lấy thời gian lưu DB
để thay thế. Migration V3 trích giá trị này từ URL cũ; bản ghi không có dữ liệu gốc cần kiểm tra thủ công.
IPN có trạng thái chưa hoàn tất/không rõ cũng không tự chuyển FAILED. Return không có quyền ghi trạng thái tiền.

### Vận hành

Trang `/admin/payment-reconciliation` có nhóm PENDING và nhóm cần kiểm tra thủ công, tra theo Payment ID,
xem 20 lượt truy vấn gần nhất, thời gian chờ và yêu cầu truy vấn lại. Không có thao tác ép SUCCESS/FAILED.

- `GET /api/admin/finance/payment-reconciliation?page=0&size=20`: danh sách cần kiểm tra thủ công.
- `GET /api/admin/finance/payments/{id}/reconciliation`: trạng thái và lịch sử request ID, mã kết quả, actor.
- `POST /api/admin/finance/payments/{id}/reconcile`: yêu cầu hỏi VNPay; vẫn áp dụng expiry, lease và cooldown.
  `queried=false` nghĩa là chưa đến hạn, đang được xử lý hoặc payment đã kết thúc.

Với MANUAL_REVIEW, đối chiếu merchant portal/sổ giao dịch của VNPay bằng `txnRef`, số tiền, thời gian và request ID.
Sau khi khắc phục cấu hình hoặc vấn đề phía merchant, hỏi lại để nhận kết quả đã ký. Nếu VNPay vẫn chưa kết luận,
liên hệ hỗ trợ merchant và giữ PENDING; không sửa SQL hay đổi FAILED để mở khóa thanh toán. Trường hợp kết quả
cuối mâu thuẫn (đã FAILED nhưng nhận SUCCESS muộn) cần xử lý sự cố tài chính với VNPay và kiểm tra các attempt
khác; luồng tự động cố ý không đoán cách bù tiền. Audit Outbox ghi người thực hiện và mã nguyên nhân, không lưu
secret hoặc URL thanh toán trong lịch sử đối soát.

V3 tạo `payment_reconciliations`, `payment_inquiry_attempts` và cột `payments.gateway_create_date`; không sửa V1/V2.
Khởi động lại Finance để Flyway chạy migration trước khi bật job. Payload payment/refund hiện có không thay đổi.

## Kiểm thử

Unit test chạy với Maven thông thường. Integration test dùng PostgreSQL và RabbitMQ thật, chỉ bật khi có biến môi trường:

```sh
docker run -d --rm --name foodrescue-finance-test-db \
  -e POSTGRES_PASSWORD=finance_test -e POSTGRES_DB=finance_test \
  -p 127.0.0.1:55439:5432 postgres:17
docker run -d --rm --name foodrescue-finance-test-rabbit \
  -p 127.0.0.1:56739:5672 rabbitmq:4-management
# Chờ PostgreSQL/RabbitMQ sẵn sàng rồi chạy:
FINANCE_TEST_DB_URL=jdbc:postgresql://localhost:55439/finance_test \
FINANCE_TEST_RABBIT_PORT=56739 \
mvn -B -f services/pom.xml -pl payment-finance-service -am verify
docker stop foodrescue-finance-test-db foodrescue-finance-test-rabbit
```

Các test xóa dữ liệu trong DB kiểm thử `finance_test`; không dùng DB nghiệp vụ. Bao phủ quyền sở hữu đơn, signature/amount, retry link, IPN lặp, Return không ghi tiền, rollback, event đảo thứ tự, refund trước IPN, reconciliation, payout cạnh tranh, confirm/retry và claim publisher đồng thời. Import `postman/finance.postman_collection.json` để thử API với token của từng vai trò. Chưa thay thế kiểm thử merchant sandbox có IPN công khai và end-to-end với các service khác.
