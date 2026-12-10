package com.foodrescue.identity.infrastructure.adapter.out.mail;

import java.text.NumberFormat;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Builds payment confirmation emails for customers. */
public final class OrderPaymentEmailTemplate {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private OrderPaymentEmailTemplate() {}

    public static EmailContent build(Details details) {
        String customerName = hasText(details.customerName()) ? details.customerName().trim() : "bạn";
        String orderCode = hasText(details.orderCode()) ? details.orderCode().trim() : "#" + details.orderId();
        String pickupCode = details.pickupCode().trim().toUpperCase(Locale.ROOT);
        String orderUrl = trimTrailingSlash(details.frontendUrl()) + "/me/orders/" + details.orderId();
        String pickupWindow = formatTime(details.pickupStart()) + " – " + formatTime(details.pickupEnd());
        String total = money(details.totalAmount());

        StringBuilder rows = new StringBuilder("""
                <tr>
                  <td style="padding:8px 0 14px 0;">
                    <div style="font-size:12px;font-weight:600;color:#5f6368;">MÃ ĐƠN HÀNG</div>
                    <div style="margin-top:4px;font-size:18px;font-weight:700;letter-spacing:0.4px;color:#202124;">%s</div>
                  </td>
                </tr>
                """.formatted(TransactionalEmailLayout.escapeHtml(orderCode)));
        rows.append(TransactionalEmailLayout.iconRow("S", "Cửa hàng",
                "Cửa hàng #" + details.storeId()));
        for (Item item : details.items()) {
            rows.append(TransactionalEmailLayout.iconRow("T", "Túi #" + item.batchId(),
                    item.quantity() + " túi · " + TransactionalEmailLayout.escapeHtml(money(item.subtotal()))));
        }
        rows.append(TransactionalEmailLayout.iconRow("H", "Thời gian nhận",
                TransactionalEmailLayout.escapeHtml(pickupWindow)));
        rows.append(TransactionalEmailLayout.iconRow("P", "Mã nhận hàng",
                "<strong style=\"color:#1E8E4E;letter-spacing:1px;\">" +
                        TransactionalEmailLayout.escapeHtml(pickupCode) + "</strong>"));
        rows.append(TransactionalEmailLayout.iconRow("$", "Tổng thanh toán",
                "<strong style=\"color:#1E8E4E;\">" + TransactionalEmailLayout.escapeHtml(total) + "</strong>"));

        String bodyHtml = """
                <tr>
                  <td style="padding:0 36px 18px 36px;">
                    <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#f8f9fa;border-radius:12px;">
                      <tr><td style="padding:10px 20px 18px 20px;">%s</td></tr>
                    </table>
                  </td>
                </tr>
                <tr>
                  <td align="center" style="padding:0 36px 22px 36px;">
                    <a href="%s" style="display:inline-block;padding:11px 26px;border-radius:999px;background-color:#1E8E4E;color:#ffffff;font-size:14px;font-weight:600;line-height:1.4;text-decoration:none;">Xem chi tiết đơn hàng</a>
                  </td>
                </tr>
                """.formatted(rows,
                TransactionalEmailLayout.escapeHtml(orderUrl));

        String subject = "FoodRescue - Thanh toán đơn " + orderCode + " thành công";
        String introHtml = "Xin chào <strong>" + TransactionalEmailLayout.escapeHtml(customerName)
                + "</strong>, FoodRescue đã nhận được thanh toán cho đơn hàng của bạn.";
        String noticeHtml = "<strong>Cách nhận túi:</strong> Đến cửa hàng trong khung giờ nhận hàng bên trên, "
                + "đưa <strong>mã nhận hàng " + TransactionalEmailLayout.escapeHtml(pickupCode)
                + "</strong> cho nhân viên để đối chiếu và xác nhận bàn giao. Chỉ sử dụng mã này cho đơn hàng của bạn.";
        String html = TransactionalEmailLayout.wrap(
                subject,
                "Thanh toán đơn " + orderCode + " đã thành công.",
                "THANH TOÁN THÀNH CÔNG",
                "#1E8E4E",
                "#E8F5EE",
                details.recipientEmail(),
                "Đơn hàng đã được thanh toán",
                introHtml,
                bodyHtml,
                noticeHtml);

        StringBuilder plain = new StringBuilder()
                .append("Xin chào ").append(customerName).append(",\n\n")
                .append("FoodRescue xác nhận đã thanh toán thành công đơn hàng của bạn.\n")
                .append("MÃ ĐƠN HÀNG: ").append(orderCode).append('\n')
                .append("Cửa hàng: #").append(details.storeId()).append('\n');
        for (Item item : details.items()) {
            plain.append("- Túi #").append(item.batchId()).append(" × ").append(item.quantity())
                    .append(": ").append(money(item.subtotal())).append('\n');
        }
        plain.append("Thời gian nhận: ").append(pickupWindow).append('\n')
                .append("MÃ NHẬN HÀNG: ").append(pickupCode).append('\n')
                .append("Tổng thanh toán: ").append(total).append('\n')
                .append("Xem chi tiết đơn hàng: ").append(orderUrl).append("\n\n")
                .append("CÁCH NHẬN TÚI:\n")
                .append("1. Đến cửa hàng trong khung giờ nhận hàng bên trên.\n")
                .append("2. Đưa mã nhận hàng cho nhân viên để đối chiếu và xác nhận bàn giao.\n")
                .append("3. Chỉ sử dụng mã nhận hàng cho đơn hàng này.");

        return new EmailContent(subject, plain.toString(), html);
    }

    private static String formatTime(String value) {
        return OffsetDateTime.parse(value).atZoneSameInstant(VIETNAM_ZONE).format(TIME_FORMATTER);
    }

    private static String money(long amount) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(amount) + " đ";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimTrailingSlash(String value) {
        String url = hasText(value) ? value.trim() : "https://sgu-foodrescue.vercel.app";
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') end--;
        return url.substring(0, end);
    }

    public record Details(String recipientEmail, String customerName, long orderId, String orderCode,
                          String pickupCode,
                          long storeId, long totalAmount, String pickupStart, String pickupEnd,
                          List<Item> items, String frontendUrl) {}
    public record Item(long batchId, int quantity, long subtotal) {}
    public record EmailContent(String subject, String plainText, String html) {}
}
