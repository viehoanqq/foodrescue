package com.foodrescue.order.api;

import com.foodrescue.buildingblocks.security.AuthenticatedUser;
import com.foodrescue.order.api.dto.OrderPageResponse;
import com.foodrescue.order.api.dto.OrderResponse;
import com.foodrescue.order.application.port.out.IStorePolicyPort;
import com.foodrescue.order.application.usecase.CustomerOrderUseCase;
import com.foodrescue.order.application.usecase.StorePickupUseCase;
import com.foodrescue.order.domain.exception.OrderException;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/store/orders")
@SecurityRequirement(name = "bearerAuth")
public class StoreOrderController {
    private final StorePickupUseCase storePickupUseCase;
    private final CustomerOrderUseCase customerOrderUseCase;
    private final IStorePolicyPort storePolicyPort;

    public StoreOrderController(
            StorePickupUseCase storePickupUseCase,
            CustomerOrderUseCase customerOrderUseCase,
            IStorePolicyPort storePolicyPort) {
        this.storePickupUseCase = storePickupUseCase;
        this.customerOrderUseCase = customerOrderUseCase;
        this.storePolicyPort = storePolicyPort;
    }

    @GetMapping
    public OrderPageResponse getStoreOrders(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long storeId = StoreControllerSupport.resolveStoreId(user, storePolicyPort);
        return storePickupUseCase.getStoreOrders(storeId, date, status, page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse getStoreOrderDetail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id) {
        Long storeId = StoreControllerSupport.resolveStoreId(user, storePolicyPort);
        return storePickupUseCase.getStoreOrderDetail(storeId, id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancelStoreOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        if (!"STORE_OWNER".equals(user.role())) {
            throw OrderException.forbidden("Chỉ chủ cửa hàng mới được huỷ đơn hàng");
        }
        Long storeId = StoreControllerSupport.resolveStoreId(user, storePolicyPort);
        String reason = body != null ? body.get("reason") : null;
        return customerOrderUseCase.storeCancelOrder(storeId, user.id(), id, reason);
    }
}
