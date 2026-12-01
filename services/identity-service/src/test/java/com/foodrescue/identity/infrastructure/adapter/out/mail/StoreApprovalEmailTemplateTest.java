package com.foodrescue.identity.infrastructure.adapter.out.mail;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StoreApprovalEmailTemplateTest {
    @Test
    void buildsEscapedHtmlAndPlainTextWithStorePortalDetails() {
        var content = StoreApprovalEmailTemplate.build(new StoreApprovalEmailTemplate.Details(
                12L,
                "Tiệm Bánh <Xanh> & Sạch",
                "105 An Dương Vương, Q.5",
                "0901234567",
                "08:00 – 21:00",
                "Nguyễn Văn A",
                "owner@example.com",
                new BigDecimal("15.00"),
                Instant.parse("2026-12-01T06:30:00Z"),
                "http://localhost:5173/"));

        assertTrue(content.subject().contains("Tiệm Bánh <Xanh> & Sạch"));
        assertTrue(content.html().contains("Tiệm Bánh &lt;Xanh&gt; &amp; Sạch"));
        assertFalse(content.html().contains("Tiệm Bánh <Xanh>"));
        assertTrue(content.html().contains("Mã #12"));
        assertTrue(content.html().contains("owner@example.com"));
        assertTrue(content.html().contains("STORE_OWNER"));
        assertTrue(content.html().contains("15%"));
        assertTrue(content.html().contains("01/12/2026 13:30 (UTC+7)"));
        assertTrue(content.html().contains("http://localhost:5173/store/login"));
        assertTrue(content.html().contains("http://localhost:5173/store/orders"));
        assertTrue(content.html().contains("http://localhost:5173/store/batches"));

        assertTrue(content.plainText().contains("Cua hang: Tiệm Bánh <Xanh> & Sạch (Ma #12)"));
        assertTrue(content.plainText().contains("Hoa hong ap dung: 15%"));
        assertTrue(content.plainText().contains("http://localhost:5173/store/login"));
    }

    @Test
    void fallsBackCleanlyWhenStoreDetailsMissing() {
        var content = StoreApprovalEmailTemplate.build(new StoreApprovalEmailTemplate.Details(
                9L, null, null, null, null, null, "owner@example.com",
                new BigDecimal("12.50"), Instant.parse("2026-12-01T06:00:00Z"), "http://localhost:5173"));

        assertTrue(content.subject().contains("Cửa hàng #9"));
        assertTrue(content.html().contains("Cửa hàng #9"));
        assertTrue(content.html().contains("12.5%"));
        assertTrue(content.plainText().contains("owner@example.com"));
    }
}
