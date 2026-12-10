package com.foodrescue.identity.infrastructure.adapter.out.mail;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Builds HTML and plain-text notification emails when an admin approves a partner store. */
public final class StoreApprovalEmailTemplate {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private StoreApprovalEmailTemplate() {}

    public static EmailContent build(Details details) {
        String storeName = hasText(details.storeName()) ? details.storeName().trim() : "Cửa hàng #" + details.storeId();
        String ownerName = hasText(details.ownerName()) ? details.ownerName().trim() : details.ownerEmail();
        String portalBase = trimTrailingSlash(hasText(details.frontendUrl())
                ? details.frontendUrl().trim() : "https://sgu-foodrescue.vercel.app");
        String loginUrl = portalBase + "/store/login";
        String ordersUrl = portalBase + "/store/orders";
        String batchesUrl = portalBase + "/store/batches";
        String staffUrl = portalBase + "/store/staff";
        String revenueUrl = portalBase + "/store/revenue";
        String profileUrl = portalBase + "/store/profile";

        String commissionDisplay = details.commissionRate() != null
                ? details.commissionRate().stripTrailingZeros().toPlainString() + "%"
                : "15%";
        String approvedAtDisplay = TIME_FORMATTER.format((details.approvedAt() != null ? details.approvedAt() : Instant.now()).atZone(VIETNAM_ZONE)) + " (UTC+7)";

        String subject = "FoodRescue - Cửa hàng \"" + storeName + "\" đã được duyệt";
        String preheader = storeName + " đã được phê duyệt. Đăng nhập lại tại cổng cửa hàng để quản trị.";

        StringBuilder rowsHtml = new StringBuilder();
        rowsHtml.append(TransactionalEmailLayout.iconRow("S", "Cửa hàng",
                TransactionalEmailLayout.escapeHtml(storeName) + " (Mã #" + details.storeId() + ")"));
        if (hasText(details.address())) {
            rowsHtml.append(TransactionalEmailLayout.iconRow("A", "Địa chỉ",
                    TransactionalEmailLayout.escapeHtml(details.address().trim())));
        }
        if (hasText(details.phone())) {
            rowsHtml.append(TransactionalEmailLayout.iconRow("P", "Số điện thoại",
                    TransactionalEmailLayout.escapeHtml(details.phone().trim())));
        }
        if (hasText(details.openHours())) {
            rowsHtml.append(TransactionalEmailLayout.iconRow("H", "Giờ hoạt động",
                    TransactionalEmailLayout.escapeHtml(details.openHours().trim())));
        }
        rowsHtml.append(TransactionalEmailLayout.iconRow("U", "Tài khoản quản trị",
                TransactionalEmailLayout.escapeHtml(details.ownerEmail())));
        rowsHtml.append(TransactionalEmailLayout.iconRow("R", "Vai trò được cấp",
                "<strong style=\"color:#1E8E4E;\">Chủ cửa hàng (STORE_OWNER)</strong>"));
        rowsHtml.append(TransactionalEmailLayout.iconRow("%", "Hoa hồng nền tảng",
                TransactionalEmailLayout.escapeHtml(commissionDisplay)));
        rowsHtml.append(TransactionalEmailLayout.iconRow("T", "Thời điểm duyệt",
                TransactionalEmailLayout.escapeHtml(approvedAtDisplay)));

        String bodyHtml = """
                          <tr>
                            <td style="padding:0 36px 18px 36px;">
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#f8f9fa;border-radius:12px;">
                                <tr>
                                  <td style="padding:18px 20px 16px 20px;">
                                    <div style="margin:0 0 4px 0;font-size:13.5px;font-weight:700;color:#202124;">Thông tin quản trị cửa hàng</div>
                                    %s
                                  </td>
                                </tr>
                                <tr>
                                  <td style="padding:14px 20px 16px 20px;border-top:2px solid #ffffff;">
                                    <div style="margin:0 0 8px 0;font-size:13.5px;font-weight:700;color:#202124;">Các chức năng quản trị sẵn sàng sử dụng:</div>
                                    <ul style="margin:0;padding:0 0 0 18px;font-size:13px;line-height:1.7;color:#3c4043;">
                                      <li>Quản lý đơn hàng &amp; bàn giao theo mã nhận: <a href="%s" style="color:#0b57d0;text-decoration:none;font-weight:500;">%s</a></li>
                                      <li>Đăng bán túi giải cứu &amp; quản lý kho: <a href="%s" style="color:#0b57d0;text-decoration:none;font-weight:500;">%s</a></li>
                                      <li>Tạo tài khoản nhân viên &amp; cập nhật hồ sơ: <a href="%s" style="color:#0b57d0;text-decoration:none;font-weight:500;">%s</a></li>
                                      <li>Theo dõi doanh thu &amp; kỳ chi trả: <a href="%s" style="color:#0b57d0;text-decoration:none;font-weight:500;">%s</a></li>
                                    </ul>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td align="center" style="padding:4px 36px 16px 36px;">
                              <a href="%s" style="display:inline-block;padding:11px 28px;border-radius:999px;background-color:#0b57d0;color:#ffffff;font-size:14px;font-weight:600;line-height:1.4;text-decoration:none;">Đăng nhập cổng cửa hàng</a>
                            </td>
                          </tr>
                """.formatted(
                rowsHtml.toString(),
                TransactionalEmailLayout.escapeHtml(ordersUrl), TransactionalEmailLayout.escapeHtml(ordersUrl),
                TransactionalEmailLayout.escapeHtml(batchesUrl), TransactionalEmailLayout.escapeHtml(batchesUrl),
                TransactionalEmailLayout.escapeHtml(staffUrl), TransactionalEmailLayout.escapeHtml(staffUrl),
                TransactionalEmailLayout.escapeHtml(revenueUrl), TransactionalEmailLayout.escapeHtml(revenueUrl),
                TransactionalEmailLayout.escapeHtml(loginUrl));

        String introHtml = "Xin chào <strong>" + TransactionalEmailLayout.escapeHtml(ownerName)
                + "</strong>, hồ sơ đối tác của bạn trên <strong>FoodRescue</strong> đã được quản trị viên phê duyệt thành công.";
        String noticeHtml = "<div style=\"margin:0 0 6px 0;\"><strong style=\"color:#D95800;\">Lưu ý quan trọng:</strong> Quyền tài khoản của bạn vừa được nâng cấp lên <strong>Chủ cửa hàng (STORE_OWNER)</strong>. Vui lòng đăng xuất phiên hiện tại và đăng nhập lại tại <a href=\""
                + TransactionalEmailLayout.escapeHtml(loginUrl)
                + "\" style=\"color:#0b57d0;font-weight:600;\">" + TransactionalEmailLayout.escapeHtml(loginUrl)
                + "</a> để kích hoạt quyền quản trị.</div>"
                + "<div>Hồ sơ cửa hàng: " + TransactionalEmailLayout.escapeHtml(profileUrl) + "</div>";

        String html = TransactionalEmailLayout.wrap(
                subject,
                preheader,
                "ĐÃ DUYỆT CỬA HÀNG",
                "#1E8E4E",
                "#E8F5EE",
                details.ownerEmail(),
                "Cửa hàng của bạn đã sẵn sàng hoạt động!",
                introHtml,
                bodyHtml,
                noticeHtml);

        StringBuilder plain = new StringBuilder();
        plain.append("Xin chao ").append(ownerName).append(",\n\n")
                .append("Ho so cua hang cua ban tren FoodRescue da duoc quan tri vien phe duyet.\n\n")
                .append("THONG TIN QUAN TRI CUA HANG:\n")
                .append("- Cua hang: ").append(storeName).append(" (Ma #").append(details.storeId()).append(")\n");
        if (hasText(details.address())) plain.append("- Dia chi: ").append(details.address().trim()).append('\n');
        if (hasText(details.phone())) plain.append("- So dien thoai: ").append(details.phone().trim()).append('\n');
        if (hasText(details.openHours())) plain.append("- Gio hoat dong: ").append(details.openHours().trim()).append('\n');
        plain.append("- Tai khoan dang nhap: ").append(details.ownerEmail()).append('\n')
                .append("- Vai tro: Chu cua hang (STORE_OWNER)\n")
                .append("- Hoa hong ap dung: ").append(commissionDisplay).append('\n')
                .append("- Thoi diem duyet: ").append(approvedAtDisplay).append("\n\n")
                .append("CONG QUAN TRI CUA HANG:\n")
                .append("- Dang nhap: ").append(loginUrl).append('\n')
                .append("- Don hang cua hang: ").append(ordersUrl).append('\n')
                .append("- Quan ly tui & danh muc: ").append(batchesUrl).append('\n')
                .append("- Quan ly nhan vien: ").append(staffUrl).append('\n')
                .append("- Ho so cua hang: ").append(profileUrl).append('\n')
                .append("- Doanh thu & chi tra: ").append(revenueUrl).append("\n\n")
                .append("Luu y: Vui long dang xuat phien khach hang (neu co) va dang nhap lai tai ")
                .append(loginUrl).append(" de nhan quyen Chu cua hang moi.");

        return new EmailContent(subject, plain.toString(), html);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimTrailingSlash(String url) {
        int end = url.length();
        while (end > 0 && url.charAt(end - 1) == '/') end--;
        return url.substring(0, end);
    }

    public record Details(
            Long storeId,
            String storeName,
            String address,
            String phone,
            String openHours,
            String ownerName,
            String ownerEmail,
            BigDecimal commissionRate,
            Instant approvedAt,
            String frontendUrl) {}

    public record EmailContent(String subject, String plainText, String html) {}
}
