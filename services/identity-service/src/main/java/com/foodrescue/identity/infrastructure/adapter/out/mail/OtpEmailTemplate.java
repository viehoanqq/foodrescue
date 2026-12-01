package com.foodrescue.identity.infrastructure.adapter.out.mail;

import com.foodrescue.identity.domain.model.enums.OtpType;

/** Builds email-client-safe HTML (inline CSS + table layout) and plain-text fallback for OTP emails. */
public final class OtpEmailTemplate {
    private OtpEmailTemplate() {}

    public static EmailContent build(OtpType type, String code) {
        return build(type, code, null);
    }

    public static EmailContent build(OtpType type, String code, String recipientEmail) {
        return switch (type) {
            case REGISTRATION -> template(
                    "FoodRescue - Mã xác minh đăng ký",
                    "XÁC MINH ĐĂNG KÝ",
                    "#1E8E4E",
                    "#E8F5EE",
                    "Hoàn tất đăng ký tài khoản",
                    "Cảm ơn bạn đã tham gia <strong>FoodRescue</strong>. Hãy nhập mã xác minh bên dưới để kích hoạt tài khoản của bạn:",
                    "Nếu bạn không thực hiện đăng ký trên FoodRescue, vui lòng bỏ qua email này.",
                    "Mã xác minh FoodRescue của bạn là: " + code
                            + "\nMã có hiệu lực trong 10 phút. Không chia sẻ mã này với người khác.",
                    code,
                    recipientEmail);
            case PASSWORD_RESET -> template(
                    "FoodRescue - Mã xác minh đặt lại mật khẩu",
                    "ĐẶT LẠI MẬT KHẨU",
                    "#D95800",
                    "#FFF1E6",
                    "Yêu cầu đặt lại mật khẩu",
                    "Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản <strong>FoodRescue</strong> của bạn. Nhập mã OTP bên dưới để xác nhận đổi mật khẩu:",
                    "Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này — mật khẩu hiện tại của bạn sẽ không thay đổi.",
                    "Mã xác minh đặt lại mật khẩu FoodRescue của bạn là: " + code
                            + "\nMã có hiệu lực trong 10 phút. Không chia sẻ mã này với người khác.",
                    code,
                    recipientEmail);
        };
    }

    private static EmailContent template(String subject, String badgeLabel, String badgeColor, String badgeBg,
                                         String heading, String introHtml, String ignoreNotice,
                                         String plainText, String code, String recipientEmail) {
        String safeCode = TransactionalEmailLayout.escapeHtml(code);
        String preheader = "Mã OTP FoodRescue của bạn là " + code + " (hiệu lực trong 10 phút).";
        String bodyHtml = """
                          <tr>
                            <td style="padding:0 36px 18px 36px;">
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#f8f9fa;border-radius:12px;">
                                <tr>
                                  <td align="center" style="padding:20px 20px 18px 20px;">
                                    <div style="margin:0 0 10px 0;font-size:12px;font-weight:700;text-transform:uppercase;letter-spacing:0.8px;color:#5f6368;">Mã xác minh OTP</div>
                                    <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#ffffff;border:1px solid #dadce0;border-radius:10px;">
                                      <tr>
                                        <td align="center" style="padding:16px 12px;">
                                          <div style="font-family:'SFMono-Regular',Consolas,'Courier New',monospace;font-size:32px;line-height:1.2;font-weight:700;letter-spacing:10px;padding-left:10px;color:#202124;">%s</div>
                                        </td>
                                      </tr>
                                    </table>
                                  </td>
                                </tr>
                                <tr>
                                  <td align="center" style="padding:14px 20px;border-top:2px solid #ffffff;font-size:13px;line-height:1.5;color:#3c4043;">
                                    Có hiệu lực trong <strong style="color:#202124;">10 phút</strong>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                """.formatted(safeCode);
        String noticeHtml = "<div style=\"margin:0 0 6px 0;\"><strong style=\"color:#d93025;\">Lưu ý bảo mật:</strong> Tuyệt đối không chia sẻ mã OTP này với bất kỳ ai.</div>"
                + "<div>" + TransactionalEmailLayout.escapeHtml(ignoreNotice) + "</div>";
        String html = TransactionalEmailLayout.wrap(
                subject, preheader, badgeLabel, badgeColor, badgeBg, recipientEmail, heading, introHtml, bodyHtml, noticeHtml);
        return new EmailContent(subject, plainText, html);
    }

    public record EmailContent(String subject, String plainText, String html) {}
}
