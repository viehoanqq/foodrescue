package com.foodrescue.identity.infrastructure.adapter.out.mail;

import java.util.Locale;

/**
 * Shared FoodRescue transactional email shell styled after Google Account notification emails
 * (email-client-safe tables, inline CSS, no SVG/JS) and HTML escaping.
 */
final class TransactionalEmailLayout {
    private TransactionalEmailLayout() {}

    static String wrap(String title, String preheader, String badgeLabel, String badgeColor, String badgeBg,
                       String heading, String introHtml, String bodyHtml, String noticeHtml) {
        return wrap(title, preheader, badgeLabel, badgeColor, badgeBg, null, heading, introHtml, bodyHtml, noticeHtml);
    }

    static String wrap(String title, String preheader, String badgeLabel, String badgeColor, String badgeBg,
                       String accountEmail, String heading, String introHtml, String bodyHtml, String noticeHtml) {
        String badgeRow = hasText(badgeLabel)
                ? """
                  <div style="margin-top:10px;">
                    <span style="display:inline-block;padding:4px 12px;border-radius:999px;background-color:%s;color:%s;font-size:11px;font-weight:700;letter-spacing:0.5px;">%s</span>
                  </div>
                  """.formatted(badgeBg, badgeColor, escapeHtml(badgeLabel))
                : "";
        String accountRow = renderAccountChip(accountEmail);
        String centerGraphic = renderCenterGraphic(badgeBg, badgeColor);

        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:#ffffff;font-family:'Google Sans','Segoe UI',Roboto,Arial,sans-serif;color:#1f1f1f;">
                  <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">%s</div>
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#ffffff;padding:24px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width:540px;background-color:#ffffff;border:1px solid #dadce0;border-radius:12px;">
                          <tr>
                            <td align="center" style="padding:34px 36px 20px 36px;">
                              <div style="font-size:22px;font-weight:700;letter-spacing:-0.4px;line-height:1.2;color:#1E8E4E;">Food<span style="color:#FF7A1A;">Rescue</span></div>
                              <h1 style="margin:14px 0 0 0;font-size:22px;line-height:1.35;font-weight:400;color:#202124;">%s</h1>
                              %s
                              %s
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:0 36px;">
                              <div style="border-top:1px solid #e0e0e0;font-size:0;line-height:0;">&nbsp;</div>
                            </td>
                          </tr>
                          %s
                          <tr>
                            <td style="padding:0 36px 16px 36px;">
                              <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color:#d3e3fd;border-radius:12px;">
                                <tr>
                                  <td width="46" valign="top" style="padding:16px 0 16px 18px;">
                                    <div style="width:20px;height:20px;border-radius:50%%;background-color:#0b57d0;color:#ffffff;font-size:12px;font-weight:700;line-height:20px;text-align:center;font-family:Georgia,serif;">i</div>
                                  </td>
                                  <td valign="top" style="padding:16px 18px 16px 0;font-size:13.5px;line-height:1.55;color:#1f1f1f;">
                                    %s
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          %s
                          <tr>
                            <td style="padding:6px 36px 32px 36px;font-size:12.5px;line-height:1.6;color:#5f6368;">
                              %s
                            </td>
                          </tr>
                        </table>
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width:540px;">
                          <tr>
                            <td align="center" style="padding:14px 16px 0 16px;font-size:11.5px;line-height:1.5;color:#70757a;">
                              Email tự động từ hệ thống <strong style="color:#5f6368;">FoodRescue</strong> · Vui lòng không trả lời email này.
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
                escapeHtml(heading),
                accountRow,
                badgeRow,
                centerGraphic,
                introHtml,
                bodyHtml,
                noticeHtml);
    }

    static String iconRow(String iconSymbol, String label, String valueHtml) {
        return """
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="margin-top:11px;">
                  <tr>
                    <td width="34" valign="top" style="padding-top:2px;">
                      <div style="width:22px;height:22px;border-radius:50%%;border:1.5px solid #9aa0a6;color:#5f6368;font-size:11px;font-weight:700;line-height:22px;text-align:center;">%s</div>
                    </td>
                    <td valign="top">
                      <div style="font-size:13.5px;font-weight:500;line-height:1.4;color:#202124;">%s</div>
                      <div style="margin-top:2px;font-size:12px;line-height:1.4;color:#5f6368;">%s</div>
                    </td>
                  </tr>
                </table>
                """.formatted(escapeHtml(iconSymbol), valueHtml, escapeHtml(label));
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

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String renderAccountChip(String accountEmail) {
        if (!hasText(accountEmail)) return "";
        String cleanEmail = accountEmail.trim();
        String initial = cleanEmail.substring(0, 1).toUpperCase(Locale.ROOT);
        return """
                <table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:12px auto 0 auto;">
                  <tr>
                    <td valign="middle">
                      <div style="width:20px;height:20px;border-radius:50%%;background-color:#1a73e8;color:#ffffff;font-size:11px;font-weight:700;line-height:20px;text-align:center;">%s</div>
                    </td>
                    <td valign="middle" style="padding-left:8px;font-size:13.5px;font-weight:500;color:#3c4043;">%s</td>
                  </tr>
                </table>
                """.formatted(escapeHtml(initial), escapeHtml(cleanEmail));
    }

    private static String renderCenterGraphic(String badgeBg, String badgeColor) {
        String bg = hasText(badgeBg) ? badgeBg : "#d3e3fd";
        String fg = hasText(badgeColor) ? badgeColor : "#0b57d0";
        return """
                <tr>
                  <td align="center" style="padding:22px 36px 18px 36px;">
                    <table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:0 auto;">
                      <tr>
                        <td valign="middle" style="padding-right:10px;">
                          <div style="width:24px;height:24px;border-radius:50%%;background-color:#d3e3fd;color:#0b57d0;font-size:11px;font-weight:700;line-height:24px;text-align:center;">@</div>
                        </td>
                        <td valign="middle">
                          <table role="presentation" cellspacing="0" cellpadding="0" border="0" style="width:62px;background-color:#f8f9fa;border:1.5px solid #9aa0a6;border-radius:10px;">
                            <tr>
                              <td align="center" style="padding:10px 8px 6px 8px;">
                                <div style="width:26px;height:26px;border-radius:50%%;background-color:%s;color:%s;font-size:12px;font-weight:700;line-height:26px;text-align:center;">FR</div>
                              </td>
                            </tr>
                            <tr>
                              <td align="center" style="padding:0 12px 10px 12px;">
                                <div style="height:4px;background-color:#dadce0;border-radius:2px;font-size:0;line-height:0;">&nbsp;</div>
                              </td>
                            </tr>
                          </table>
                        </td>
                        <td valign="middle" style="padding-left:10px;">
                          <div style="width:24px;height:24px;border-radius:50%%;background-color:#e8f5ee;color:#1E8E4E;font-size:12px;font-weight:700;line-height:24px;text-align:center;">&#10003;</div>
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
                """.formatted(bg, fg);
    }
}
