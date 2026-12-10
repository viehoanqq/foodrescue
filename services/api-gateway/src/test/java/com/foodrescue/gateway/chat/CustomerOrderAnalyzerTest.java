package com.foodrescue.gateway.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CustomerOrderAnalyzerTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void filtersOrdersByVietnamCalendarDate() {
        List<JsonNode> orders = List.of(
                order(1, "2026-12-09T17:10:00Z"),
                order(2, "2026-12-10T12:00:00"),
                order(3, "2026-12-10T17:00:00Z"),
                order(4, "2026-12-09T16:59:00Z"));

        ObjectNode result = CustomerOrderAnalyzer.analyze(
                orders, LocalDate.of(2026, 12, 10), null, null, null, null, Map.of(), mapper);

        assertEquals(2, result.path("totalOrders").asInt());
        assertEquals("2026-12-10", result.path("filterDate").asText());
        assertEquals(1, result.path("orders").get(0).path("id").asLong());
        assertEquals(2, result.path("orders").get(1).path("id").asLong());
    }

    private JsonNode order(long id, String createdAt) {
        ObjectNode order = mapper.createObjectNode();
        order.put("id", id);
        order.put("orderCode", "FR-" + id);
        order.put("storeId", 1);
        order.put("itemCount", 1);
        order.put("totalAmount", 10000);
        order.put("status", "COMPLETED");
        order.put("paymentStatus", "PAID");
        order.put("createdAt", createdAt);
        return order;
    }
}
