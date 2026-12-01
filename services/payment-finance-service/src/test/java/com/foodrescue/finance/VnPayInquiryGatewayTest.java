package com.foodrescue.finance;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.finance.domain.model.PaymentInquiry.*;
import com.foodrescue.finance.infrastructure.adapter.out.http.VnPayInquiryGateway;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class VnPayInquiryGatewayTest {
    final ObjectMapper mapper = new ObjectMapper();
    final AtomicReference<Map<String, String>> request = new AtomicReference<>();
    HttpServer server;
    VnPayInquiryGateway gateway;
    Map<String, String> response;
    boolean tamper;
    final Task task = new Task(1, 15, "ref-15", new BigDecimal("50000"), "20261130070000",
            LocalDateTime.of(2026, 11, 30, 7, 10), UUID.randomUUID(), UUID.randomUUID(), 1, null);

    @BeforeEach
    void setup() throws Exception {
        response = new LinkedHashMap<>(Map.of(
                "vnp_ResponseId", "response1", "vnp_Command", "querydr", "vnp_ResponseCode", "00",
                "vnp_Message", "Query Success", "vnp_TmnCode", "merchant", "vnp_TxnRef", "ref-15",
                "vnp_Amount", "5000000", "vnp_TransactionType", "01", "vnp_TransactionStatus", "00"));
        response.put("vnp_TransactionNo", "123456");
        response.put("vnp_BankCode", "NCB");
        response.put("vnp_PayDate", "20261130070500");
        response.put("vnp_OrderInfo", "Query transaction");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/query", exchange -> {
            request.set(mapper.readValue(exchange.getRequestBody(), new TypeReference<>() {}));
            String[] fields = {"vnp_ResponseId", "vnp_Command", "vnp_ResponseCode", "vnp_Message", "vnp_TmnCode",
                    "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate", "vnp_TransactionNo",
                    "vnp_TransactionType", "vnp_TransactionStatus", "vnp_OrderInfo", "vnp_PromotionCode", "vnp_PromotionAmount"};
            response.put("vnp_SecureHash", sign(String.join("|", Arrays.stream(fields)
                    .map(f -> response.getOrDefault(f, "")).toList())));
            if (tamper) response.put("vnp_Amount", "1");
            byte[] body = mapper.writeValueAsBytes(response);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        gateway = new VnPayInquiryGateway("merchant", "secret",
                "http://127.0.0.1:" + server.getAddress().getPort() + "/query", "127.0.0.1");
    }

    @AfterEach
    void close() { server.stop(0); }

    Result query() { return gateway.query(task, LocalDateTime.of(2026, 11, 30, 7, 15)); }

    @Test
    void signsQueryUsingOriginalPayDateAndVerifiesSuccess() {
        var result = query();
        assertEquals(Outcome.SUCCESS, result.outcome());
        assertTrue(result.callback().success());
        assertEquals(new BigDecimal("50000"), result.callback().amount());
        var sent = request.get();
        assertEquals("20261130070000", sent.get("vnp_TransactionDate"));
        assertEquals("20261130071500", sent.get("vnp_CreateDate"));
        assertEquals(task.requestId().toString().replace("-", ""), sent.get("vnp_RequestId"));
        String data = sent.get("vnp_RequestId") + "|2.1.0|querydr|merchant|ref-15|20261130070000|"
                + "20261130071500|127.0.0.1|Doi soat giao dich ref-15";
        assertEquals(sign(data), sent.get("vnp_SecureHash"));
    }

    @Test
    void querySuccessDoesNotMeanPaymentSuccess() {
        response.put("vnp_TransactionStatus", "01");
        assertEquals(Outcome.RETRY, query().outcome());
    }

    @Test
    void onlyDefinitiveErrorUnlocksFailedAttempt() {
        response.put("vnp_TransactionStatus", "02");
        var result = query();
        assertEquals(Outcome.FAILED, result.outcome());
        assertFalse(result.callback().success());
        assertEquals("02", result.callback().responseCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"91", "94", "99"})
    void apiErrorsAreNotFailedPayments(String code) {
        response.put("vnp_ResponseCode", code);
        assertEquals(Outcome.RETRY, query().outcome());
    }

    @ParameterizedTest
    @ValueSource(strings = {"04", "05", "06", "07", "09", "88"})
    void uncertainStatusesRequireReview(String status) {
        response.put("vnp_TransactionStatus", status);
        assertEquals(Outcome.REVIEW, query().outcome());
    }

    @Test
    void rejectsTamperedResponse() {
        tamper = true;
        assertEquals("QUERY_SIGNATURE_INVALID", query().code());
    }

    @Test
    void rejectsSignedAmountMismatch() {
        response.put("vnp_Amount", "4000000");
        assertEquals("QUERY_AMOUNT_MISMATCH", query().code());
    }

    @Test
    void rejectsSignedWrongTransaction() {
        response.put("vnp_TxnRef", "other");
        assertEquals("QUERY_REFERENCE_MISMATCH", query().code());
    }

    @Test
    void rejectsRefundResponse() {
        response.put("vnp_TransactionType", "02");
        assertEquals("NOT_A_PAYMENT", query().code());
    }

    @Test
    void missingOriginalDateNeverUsesPersistenceTimeAsSubstitute() {
        var missing = new Task(1, 15, "ref-15", task.amount(), null, task.expiresAt(), task.token(), task.requestId(), 1, null);
        assertEquals("ORIGINAL_CREATE_DATE_MISSING", gateway.query(missing, LocalDateTime.now()).code());
        assertNull(request.get());
    }

    @Test
    void unavailableGatewayIsRetriedWithoutMarkingFailure() {
        server.stop(0);
        assertEquals(Outcome.RETRY, query().outcome());
    }

    @Test
    void acceptsSignedResponseWithoutOptionalCommand() {
        response.remove("vnp_Command");
        assertEquals(Outcome.SUCCESS, query().outcome());
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec("secret".getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}
