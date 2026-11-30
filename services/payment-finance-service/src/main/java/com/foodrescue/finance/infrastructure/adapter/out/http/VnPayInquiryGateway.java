package com.foodrescue.finance.infrastructure.adapter.out.http;

import com.foodrescue.finance.application.port.out.PaymentInquiryGateway;
import com.foodrescue.finance.domain.exception.FinanceException;
import com.foodrescue.finance.domain.model.FinanceModels.Callback;
import com.foodrescue.finance.domain.model.PaymentInquiry.*;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** QueryDR has its own pipe-delimited signature; the PAY URL canonicalizer must not be used. */
public class VnPayInquiryGateway implements PaymentInquiryGateway {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String[] RESPONSE_FIELDS = {
        "vnp_ResponseId", "vnp_Command", "vnp_ResponseCode", "vnp_Message", "vnp_TmnCode",
        "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate", "vnp_TransactionNo",
        "vnp_TransactionType", "vnp_TransactionStatus", "vnp_OrderInfo", "vnp_PromotionCode",
        "vnp_PromotionAmount"
    };
    private final String merchant, secret, serverIp;
    private final RestClient client;

    public VnPayInquiryGateway(String merchant, String secret, String endpoint, String serverIp) {
        this.merchant = merchant;
        this.secret = secret;
        this.serverIp = serverIp;
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder().baseUrl(endpoint).requestFactory(factory).build();
    }

    @Override
    public boolean available() {
        return !merchant.isBlank() && !secret.isBlank() && !serverIp.isBlank();
    }

    @Override
    public Result query(Task task, LocalDateTime now) {
        if (!available()) throw new FinanceException(503, "VNPAY_NOT_CONFIGURED", "Chưa cấu hình đối soát VNPay");
        if (task.transactionDate() == null || !task.transactionDate().matches("[0-9]{14}"))
            return Result.review("ORIGINAL_CREATE_DATE_MISSING");
        Map<String, String> request = new LinkedHashMap<>();
        request.put("vnp_RequestId", task.requestId().toString().replace("-", ""));
        request.put("vnp_Version", "2.1.0");
        request.put("vnp_Command", "querydr");
        request.put("vnp_TmnCode", merchant);
        request.put("vnp_TxnRef", task.txnRef());
        request.put("vnp_TransactionDate", task.transactionDate());
        request.put("vnp_CreateDate", DATE.format(now));
        request.put("vnp_IpAddr", serverIp);
        request.put("vnp_OrderInfo", "Doi soat giao dich " + task.txnRef());
        request.put("vnp_SecureHash", sign(String.join("|", request.values())));
        try {
            Map<String, String> response = client.post().contentType(MediaType.APPLICATION_JSON)
                    .body(request).retrieve().body(new ParameterizedTypeReference<>() {});
            return verify(task, response);
        } catch (RestClientException ex) {
            return Result.retry("QUERY_TRANSPORT_ERROR");
        }
    }

    private Result verify(Task task, Map<String, String> response) {
        if (response == null) return Result.review("EMPTY_RESPONSE");
        String hash = response.getOrDefault("vnp_SecureHash", "");
        String data = String.join("|", Arrays.stream(RESPONSE_FIELDS)
                .map(key -> Objects.toString(response.get(key), "")).toList());
        if (!hash.matches("[a-fA-F0-9]{128}") || !MessageDigest.isEqual(
                hash.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII),
                sign(data).getBytes(StandardCharsets.US_ASCII)))
            return Result.review("QUERY_SIGNATURE_INVALID");
        String command = response.get("vnp_Command"); // Optional in the QueryDR response specification.
        if (!merchant.equals(response.get("vnp_TmnCode"))
                || !task.txnRef().equals(response.get("vnp_TxnRef"))
                || (command != null && !command.isBlank() && !"querydr".equals(command)))
            return Result.review("QUERY_REFERENCE_MISMATCH");
        String code = response.get("vnp_ResponseCode"), status = response.get("vnp_TransactionStatus");
        // 91 (not found), 94 (rate limit) and API errors do not prove a failed payment.
        if (!"00".equals(code)) return new Result(Outcome.RETRY, null, "QUERY_" + safeCode(code), status);
        if (!"01".equals(response.get("vnp_TransactionType"))) return Result.review("NOT_A_PAYMENT");
        try {
            String raw = response.getOrDefault("vnp_Amount", "");
            if (!raw.matches("[0-9]{1,16}")) return Result.review("QUERY_AMOUNT_INVALID");
            BigDecimal amount = new BigDecimal(raw).divide(BigDecimal.valueOf(100));
            if (amount.compareTo(task.amount()) != 0) return Result.review("QUERY_AMOUNT_MISMATCH");
            if ("01".equals(status)) return new Result(Outcome.RETRY, null, "GATEWAY_PENDING", status);
            if (!Set.of("00", "02").contains(Objects.toString(status, "")))
                return new Result(Outcome.REVIEW, null, "GATEWAY_REQUIRES_REVIEW", status);
            boolean success = "00".equals(status);
            String number = response.get("vnp_TransactionNo"), bank = response.get("vnp_BankCode");
            if (success && (number == null || !number.matches("[0-9]{1,15}")))
                return Result.review("QUERY_TRANSACTION_NUMBER_INVALID");
            if (bank != null && bank.length() > 20) return Result.review("QUERY_BANK_INVALID");
            if (number != null && number.length() > 64) return Result.review("QUERY_TRANSACTION_NUMBER_INVALID");
            LocalDateTime paid = success ? LocalDateTime.parse(response.get("vnp_PayDate"), DATE) : null;
            return new Result(success ? Outcome.SUCCESS : Outcome.FAILED,
                    new Callback(task.txnRef(), amount, success ? "00" : "02", status, number, bank, paid),
                    "QUERY_00", status);
        } catch (RuntimeException ex) {
            return Result.review("QUERY_PAYLOAD_INVALID");
        }
    }

    private String safeCode(String code) {
        return code != null && code.matches("[0-9]{2}") ? code : "INVALID";
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
