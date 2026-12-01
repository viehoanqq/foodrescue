package com.foodrescue.identity.infrastructure.adapter.out.mail;

/** Shared FoodRescue transactional email shell (email-client-safe tables + inline CSS) and HTML escaping. */
final class TransactionalEmailLayout {
    private TransactionalEmailLayout() {}

    static String wrap(String title, String preheader, String badgeLabel, String badgeColor, String badgeBg,
                       String heading, String introHtml, String bodyHtml, String noticeHtml) {
        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f3faf5;font-family:'Be Vietnam Pro','Segoe UI',Roboto,Arial,sans-serif;color:#1F1F1F;">
                  <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">%s</div>
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#f3faf5;padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width:560px;background-color:#ffffff;border-radius:20px;border:1px solid #dce9e2;box-shadow:0 10px 30px rgba(27,68,48,0.08);overflow:hidden;">
                          <tr>
                            <td style="height:6px;background:linear-gradient(90deg,#28694e 0%%,#1E8E4E 65%%,#FF7A1A 100%%);background-color:#28694e;font-size:0;line-height:0;">&nbsp;</td>
                          </tr>
                          <tr>
                            <td style="padding:28px 32px 16px 32px;">
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0">
                                <tr>
                                  <td align="left" style="vertical-align:middle;">
                                    <span style="display:inline-block;font-size:22px;font-weight:700;letter-spacing:-0.3px;color:#173d2f;">Food<span style="color:#FF7A1A;">Rescue</span></span>
                                  </td>
                                  <td align="right" style="vertical-align:middle;">
                                    <span style="display:inline-block;padding:5px 12px;border-radius:999px;background-color:%s;color:%s;font-size:11px;font-weight:700;letter-spacing:0.6px;">%s</span>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:8px 32px 0 32px;">
                              <h1 style="margin:0 0 10px 0;font-size:22px;line-height:1.35;font-weight:700;color:#173d2f;">%s</h1>
                              <p style="margin:0 0 22px 0;font-size:15px;line-height:1.6;color:#4B5563;">%s</p>
                            </td>
                          </tr>
                          %s
                          <tr>
                            <td style="padding:0 32px 26px 32px;">
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#FAFAFA;border-radius:12px;border:1px solid #EEEEEE;">
                                <tr>
                                  <td style="padding:14px 16px;font-size:13px;line-height:1.55;color:#6B7280;">
                                    %s
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 32px 24px 32px;border-top:1px solid #EEEEEE;text-align:center;font-size:12px;line-height:1.5;color:#9CA3AF;">
                              Email tự động từ hệ thống <strong style="color:#28694e;">FoodRescue</strong> · Vui lòng không trả lời email này.
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                escapeHtml(title),
                escapeHtml(preheader),
                badgeBg,
                badgeColor,
                escapeHtml(badgeLabel),
                escapeHtml(heading),
                introHtml,
                bodyHtml,
                noticeHtml);
    }

    static String escapeHtml(String raw) {
        if (raw == null) return "";
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
