package com.foodrescue.finance.api;

import com.foodrescue.buildingblocks.security.AuthenticatedUser;
import com.foodrescue.finance.application.port.out.PendingPaymentStore;
import com.foodrescue.finance.application.usecase.PaymentReconciliationUseCase;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/finance")
@SecurityRequirement(name = "bearerAuth")
public class PaymentReconciliationController {
    private final PendingPaymentStore store;
    private final PaymentReconciliationUseCase useCase;

    public PaymentReconciliationController(PendingPaymentStore store, PaymentReconciliationUseCase useCase) {
        this.store = store;
        this.useCase = useCase;
    }

    @GetMapping("/payment-reconciliation")
    public Map<String, Object> reviews(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return store.manualReviews(page, size);
    }

    @GetMapping("/payments/{id}/reconciliation")
    public Map<String, Object> detail(@PathVariable long id) {
        return store.detail(id);
    }

    @PostMapping("/payments/{id}/reconcile")
    public Map<String, Object> reconcile(@PathVariable long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return useCase.reconcile(id, user.id());
    }
}
