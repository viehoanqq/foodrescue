package com.foodrescue.identity.infrastructure.adapter.out.mail;

import com.foodrescue.identity.domain.model.enums.OtpType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OtpEmailTemplateTest {
    @Test
    void rendersRegistrationOtpInGoogleStyleLayoutWithOriginalContent() {
        var content = OtpEmailTemplate.build(OtpType.REGISTRATION, "482913", "user+test@example.com");

        assertEquals("FoodRescue - Mã xác minh đăng ký", content.subject());
        assertTrue(content.html().contains("Hoàn tất đăng ký tài khoản"));
        assertTrue(content.html().contains("Cảm ơn bạn đã tham gia <strong>FoodRescue</strong>."));
        assertTrue(content.html().contains("user+test@example.com"));
        assertTrue(content.html().contains("482913"));
        assertTrue(content.html().contains("#d3e3fd"));
        assertTrue(content.html().contains("#f8f9fa"));
        assertTrue(content.plainText().contains("482913"));
    }

    @Test
    void rendersPasswordResetOtpAndEscapesMaliciousInput() {
        var content = OtpEmailTemplate.build(OtpType.PASSWORD_RESET, "<script>123456</script>", "reset\"<tag>@example.com");

        assertEquals("FoodRescue - Mã xác minh đặt lại mật khẩu", content.subject());
        assertTrue(content.html().contains("Yêu cầu đặt lại mật khẩu"));
        assertTrue(content.html().contains("&lt;script&gt;123456&lt;/script&gt;"));
        assertFalse(content.html().contains("<script>"));
        assertTrue(content.html().contains("reset&quot;&lt;tag&gt;@example.com"));
    }
}

