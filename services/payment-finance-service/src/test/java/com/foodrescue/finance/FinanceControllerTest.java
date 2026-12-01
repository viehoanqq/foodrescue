package com.foodrescue.finance;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.foodrescue.finance.api.FinanceController;
import com.foodrescue.finance.api.FinanceErrors;
import com.foodrescue.finance.application.port.out.*;
import com.foodrescue.finance.application.usecase.FinanceUseCase;
import com.foodrescue.finance.domain.model.FinanceModels.*;
import com.foodrescue.finance.infrastructure.config.FinanceSecurity;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest
@ContextConfiguration(classes = FinanceControllerTest.Config.class)
class FinanceControllerTest {
    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PERIOD = "{\"from\":\"2026-11-01\",\"to\":\"2026-11-30\"}";
    private static HttpServer identity;
    private static volatile String role = "STORE_OWNER";

    @Configuration
    @Import({FinanceController.class, FinanceErrors.class, FinanceSecurity.class})
    static class Config {
        @Bean
        FinanceUseCase useCase(FinanceDependencies dependencies, FinanceLedger ledger, PaymentGateway gateway) {
            return new FinanceUseCase(dependencies, ledger, gateway, Clock.systemUTC());
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        identity = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        identity.createContext("/internal/users/42/status", exchange -> {
            byte[] body = ("{\"userId\":42,\"status\":\"ACTIVE\",\"role\":\"" + role
                    + "\",\"fullName\":\"Owner\",\"storeId\":999,\"tokenVersion\":0,"
                    + "\"mustChangePassword\":false}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        identity.start();
        registry.add("app.jwt.secret", () -> SECRET);
        registry.add("app.internal-api-key", () -> "test-internal-key");
        registry.add("app.identity-service-url", () -> "http://127.0.0.1:" + identity.getAddress().getPort());
    }

    @AfterAll
    static void stopIdentity() {
        if (identity != null) identity.stop(0);
    }

    @Autowired MockMvc mvc;
    @MockBean FinanceDependencies dependencies;
    @MockBean FinanceLedger ledger;
    @MockBean FinanceReports reports;
    @MockBean PaymentGateway gateway;

    @BeforeEach
    void owner() {
        role = "STORE_OWNER";
    }

    private String authorization() {
        return "Bearer " + Jwts.builder().subject("42").claim("ver", 0)
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    @Test
    void ownerRequestIgnoresCallerStoreAndMoneyAndCreatesPendingPayout() throws Exception {
        String auth = authorization();
        var account = new Account(7L, "APPROVED", "Bank", "123456789", "Owner");
        var expected = new PayoutRequest(7, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        when(dependencies.ownerStore(auth)).thenReturn(7L);
        when(dependencies.account(eq(7L), any())).thenReturn(account);
        when(ledger.createPayout(eq(expected), eq(account), eq(42L), eq("owner-request"), any()))
                .thenReturn(Map.of("id", 10L, "status", "PENDING", "store_id", 7L));
        mvc.perform(post("/api/store/payouts/request")
                        .header("Authorization", auth).header("Idempotency-Key", "owner-request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"from\":\"2026-11-01\",\"to\":\"2026-11-30\","
                                + "\"storeId\":999,\"netAmount\":999999,\"status\":\"PAID\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.store_id").value(7));
        verify(ledger).createPayout(eq(expected), eq(account), eq(42L), eq("owner-request"), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER", "STORE_STAFF", "ADMIN"})
    void nonOwnersCannotRequestPayout(String currentRole) throws Exception {
        role = currentRole;
        mvc.perform(post("/api/store/payouts/request").header("Authorization", authorization())
                        .header("Idempotency-Key", "key").contentType(MediaType.APPLICATION_JSON).content(PERIOD))
                .andExpect(status().isForbidden());
        verifyNoInteractions(dependencies, ledger);
    }

    @Test
    void anonymousCannotRequestPayout() throws Exception {
        mvc.perform(post("/api/store/payouts/request").header("Idempotency-Key", "key")
                        .contentType(MediaType.APPLICATION_JSON).content(PERIOD))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(dependencies, ledger);
    }

    @Test
    void ownerCannotMarkPayoutPaid() throws Exception {
        mvc.perform(post("/api/admin/payouts/10/paid").header("Authorization", authorization())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transferRef\":\"BANK-1\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(ledger);
    }

    @Test
    void missingKeyAndDatesReturnValidationError() throws Exception {
        mvc.perform(post("/api/store/payouts/request").header("Authorization", authorization())
                        .contentType(MediaType.APPLICATION_JSON).content(PERIOD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/store/payouts/request").header("Authorization", authorization())
                        .header("Idempotency-Key", "key").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(dependencies, ledger);
    }

    @Test
    void bothPaymentPathsReuseTheSameCustomerAndIdempotencyKey() throws Exception {
        role = "CUSTOMER";
        var link = new Link(3, 1, "ref", "https://sandbox.test/payment", "PENDING");
        when(ledger.existing(42, "payment-key", 1)).thenReturn(link);
        for (String path : new String[] {"/api/payments/vnpay-url", "/api/payments/create-url"}) {
            mvc.perform(post(path).header("Authorization", authorization())
                            .header("Idempotency-Key", "payment-key")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"orderId\":1}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.paymentId").value(3))
                    .andExpect(jsonPath("$.paymentUrl").value(link.paymentUrl()));
        }
        verify(ledger, times(2)).existing(42, "payment-key", 1);
        verifyNoInteractions(dependencies, gateway);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/payments/vnpay-url", "/api/payments/create-url"})
    void ownerCannotCreateCustomerPayment(String path) throws Exception {
        mvc.perform(post(path).header("Authorization", authorization())
                        .header("Idempotency-Key", "payment-key")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"orderId\":1}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(dependencies, ledger, gateway);
    }
}
