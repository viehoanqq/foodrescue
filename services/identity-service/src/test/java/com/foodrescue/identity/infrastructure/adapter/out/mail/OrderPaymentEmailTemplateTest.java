package com.foodrescue.identity.infrastructure.adapter.out.mail;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderPaymentEmailTemplateTest {
    @Test
    void includesOrderPaymentAndPickupDetailsAndEscapesCustomerName() {
        var content = OrderPaymentEmailTemplate.build(new OrderPaymentEmailTemplate.Details(
                "customer@example.com",
                "<An>",
                10L,
                "FR-261206-0010",
                "A1B2C3",
                2L,
                50000L,
                "2026-12-06T15:05+07:00",
                "2026-12-06T17:05+07:00",
                List.of(new OrderPaymentEmailTemplate.Item(5L, 2, 50000L)),
                "https://sgu-foodrescue.vercel.app/"));

        assertTrue(content.subject().contains("FR-261206-0010"));
        assertTrue(content.html().contains("&lt;An&gt;"));
        assertFalse(content.html().contains("<An>"));
        assertTrue(content.html().contains("MÃ ĐƠN HÀNG"));
        assertTrue(content.html().contains("A1B2C3"));
        assertTrue(content.html().contains("Cách nhận túi"));
        assertTrue(content.html().contains("Túi #5"));
        assertTrue(content.html().contains("06/12/2026 15:05"));
        assertTrue(content.html().contains("50.000"));
        assertTrue(content.html().contains("https://sgu-foodrescue.vercel.app/me/orders/10"));
        assertTrue(content.plainText().contains("Thời gian nhận: 06/12/2026 15:05"));
        assertTrue(content.plainText().contains("MÃ NHẬN HÀNG: A1B2C3"));
        assertTrue(content.plainText().contains("2. Đưa mã nhận hàng"));
    }

    @Test
    void fallsBackToProductionFrontendUrlWhenMissing() {
        var content = OrderPaymentEmailTemplate.build(new OrderPaymentEmailTemplate.Details(
                "customer@example.com", "An", 10L, "FR-261206-0010", "A1B2C3", 2L,
                50000L, "2026-12-06T15:05+07:00", "2026-12-06T17:05+07:00",
                List.of(new OrderPaymentEmailTemplate.Item(5L, 2, 50000L)), null));

        assertTrue(content.html().contains("https://sgu-foodrescue.vercel.app/me/orders/10"));
    }
}
