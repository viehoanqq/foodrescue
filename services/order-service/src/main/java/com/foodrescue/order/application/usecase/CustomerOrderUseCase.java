package com.foodrescue.order.application.usecase;

import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.order.api.dto.OrderPageResponse;
import com.foodrescue.order.api.dto.OrderItemResponse;
import com.foodrescue.order.api.dto.OrderResponse;
import com.foodrescue.order.application.port.out.IBatchDirectoryPort;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.domain.exception.OrderException;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderItemEntity;
import java.time.LocalDateTime;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerOrderUseCase {
    private static final Logger log = LoggerFactory.getLogger(CustomerOrderUseCase.class);

    private final SpringDataOrderRepository orderRepository;
    private final SpringDataOrderItemRepository orderItemRepository;
    private final IInventoryPort inventoryPort;
    private final IOutboxPort outboxPort;
    private final IBatchDirectoryPort batchDirectory;

    public CustomerOrderUseCase(
            SpringDataOrderRepository orderRepository,
            SpringDataOrderItemRepository orderItemRepository,
            IInventoryPort inventoryPort,
            IOutboxPort outboxPort) {
        this(orderRepository, orderItemRepository, inventoryPort, outboxPort, null);
    }

    @Autowired
    public CustomerOrderUseCase(
            SpringDataOrderRepository orderRepository,
            SpringDataOrderItemRepository orderItemRepository,
            IInventoryPort inventoryPort,
            IOutboxPort outboxPort,
            IBatchDirectoryPort batchDirectory) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.inventoryPort = inventoryPort;
        this.outboxPort = outboxPort;
        this.batchDirectory = batchDirectory;
    }

    @Transactional(readOnly = true)
    public OrderPageResponse getMyOrders(Long customerId, String status, int page, int size) {
        var responses = orderRepository.findCustomerOrders(customerId, parseStatusFilter(status), paging(page, size))
                .map(this::toResponse);
        return OrderPageResponse.from(enrichBatchDetails(responses));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long customerId, Long orderId) {
        OrderEntity order = orderRepository.findById(orderId)
                .orElseThrow(() -> OrderException.notFound("Không tìm thấy đơn hàng #" + orderId));

        if (!order.getCustomerId().equals(customerId)) {
            throw OrderException.forbidden("Bạn không có quyền truy cập đơn hàng này");
        }

        return enrichBatchDetails(toResponse(order));
    }

    @Transactional
    public OrderResponse cancelOrder(Long customerId, Long orderId, String reason) {
        OrderEntity order = orderRepository.findLockedById(orderId)
                .orElseThrow(() -> OrderException.notFound("Không tìm thấy đơn hàng #" + orderId));

        if (!order.getCustomerId().equals(customerId)) {
            throw OrderException.forbidden("Bạn không có quyền huỷ đơn hàng này");
        }

        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == null || !currentStatus.canCancelByCustomer()) {
            throw OrderException.conflict("ORDER_STATUS_CONFLICT", "Đơn hàng ở trạng thái " + currentStatus + " không thể huỷ");
        }

        String displayReason = reason != null && !reason.isBlank() ? reason : "Khách hàng huỷ đơn";
        return cancelAndNotify(order, customerId, displayReason, "CUSTOMER_CANCELLED", "ORDER_CANCELLED");
    }

    @Transactional(readOnly = true)
    public OrderPageResponse getAllOrdersForAdmin(String code, String status, int page, int size) {
        var responses = orderRepository.findAdminOrders(parseStatusFilter(status), normalize(code), paging(page, size))
                .map(this::toResponse);
        return OrderPageResponse.from(enrichBatchDetails(responses));
    }

    public static OrderStatus parseStatusFilter(String raw) {
        try {
            return OrderStatus.fromNullable(raw).orElse(null);
        } catch (IllegalArgumentException ex) {
            throw OrderException.validation("Trạng thái đơn hàng không hợp lệ: " + raw);
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    public static PageRequest paging(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw OrderException.validation("page phải >= 0 và size phải từ 1 đến 100");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderByIdForAdmin(Long orderId) {
        OrderEntity order = orderRepository.findById(orderId)
                .orElseThrow(() -> OrderException.notFound("Không tìm thấy đơn hàng #" + orderId));
        return enrichBatchDetails(toResponse(order));
    }

    @Transactional
    public OrderResponse adminCancelOrder(Long adminId, Long orderId, String reason) {
        OrderEntity order = orderRepository.findLockedById(orderId)
                .orElseThrow(() -> OrderException.notFound("Không tìm thấy đơn hàng #" + orderId));

        OrderStatus currentStatus = order.getStatus();
        if (currentStatus != null && currentStatus.isTerminalForAdmin()) {
            throw OrderException.conflict("ORDER_STATUS_CONFLICT", "Đơn hàng ở trạng thái " + currentStatus + " không thể huỷ");
        }

        String displayReason = reason != null && !reason.isBlank() ? reason : "Quản trị viên huỷ đơn";
        return cancelAndNotify(order, adminId, displayReason, "ADMIN_CANCELLED", "ADMIN_ORDER_CANCELLED");
    }

    @Transactional
    public OrderResponse storeCancelOrder(Long storeId, Long actorId, Long orderId, String reason) {
        OrderEntity order = orderRepository.findLockedById(orderId)
                .orElseThrow(() -> OrderException.notFound("Không tìm thấy đơn hàng #" + orderId));

        if (!order.getStoreId().equals(storeId)) {
            throw OrderException.forbidden("Đơn hàng không thuộc cửa hàng này");
        }

        OrderStatus currentStatus = order.getStatus();
        if (currentStatus != null && currentStatus.isTerminalForAdmin()) {
            throw OrderException.conflict("ORDER_STATUS_CONFLICT", "Đơn hàng ở trạng thái " + currentStatus + " không thể huỷ");
        }

        String displayReason = reason != null && !reason.isBlank() ? reason.trim() : "Cửa hàng huỷ đơn";
        return cancelAndNotify(order, actorId, displayReason, "STORE_CANCELLED", "STORE_ORDER_CANCELLED");
    }

    private OrderResponse cancelAndNotify(
            OrderEntity order, Long actorId, String displayReason, String refundReasonCode, String auditAction) {
        LocalDateTime now = LocalDateTime.now(OrderOutboxSupport.VIETNAM_ZONE);
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelReason(displayReason);
        order.setCancelledBy(actorId);
        order.setCancelledAt(now);
        order.setAggregateVersion(order.getAggregateVersion() + 1);

        boolean wasPaid = order.getPaymentStatus() != null && order.getPaymentStatus().isPaid();
        if (wasPaid) {
            order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        }

        OrderEntity savedOrder = orderRepository.save(order);

        if (savedOrder.getReservationId() != null) {
            try {
                inventoryPort.release(savedOrder.getReservationId(), UUID.randomUUID());
            } catch (Exception ex) {
                log.warn("Failed to release reservation on cancel orderId={}: {}", savedOrder.getId(), ex.getMessage());
            }
        }

        UUID correlationId = UUID.randomUUID();
        List<OrderItemEntity> items = orderItemRepository.findByOrderId(savedOrder.getId());
        outboxPort.append(OrderOutboxSupport.stateChangedEvent(savedOrder, items, correlationId, actorId));

        if (wasPaid) {
            outboxPort.append(OrderOutboxSupport.refundRequiredEvent(
                    savedOrder, refundReasonCode, savedOrder.getCancelledAt(), correlationId, actorId));
        }

        Map<String, Object> auditPayload = Map.of(
                "action", auditAction,
                "entityType", "ORDER",
                "entityId", savedOrder.getId().toString(),
                "amount", savedOrder.getTotalAmount().longValue(),
                "detail", savedOrder.getCancelReason()
        );
        outboxPort.append(EventEnvelope.create(
                MessagingNames.AUDIT_ACTION_EVENT,
                "Order",
                savedOrder.getId().toString(),
                savedOrder.getAggregateVersion(),
                correlationId,
                null,
                actorId,
                auditPayload));

        return enrichBatchDetails(toResponse(savedOrder));
    }

    private org.springframework.data.domain.Page<OrderResponse> enrichBatchDetails(
            org.springframework.data.domain.Page<OrderResponse> responses) {
        if (batchDirectory == null) return responses;
        List<Long> batchIds = responses.getContent().stream()
                .flatMap(order -> order.items().stream())
                .map(OrderItemResponse::batchId)
                .distinct()
                .toList();
        return enrichBatchDetails(responses, findBatchDetails(batchIds));
    }

    private OrderResponse enrichBatchDetails(OrderResponse response) {
        if (batchDirectory == null) return response;
        List<Long> batchIds = response.items().stream().map(OrderItemResponse::batchId).distinct().toList();
        return enrichBatchDetails(response, findBatchDetails(batchIds));
    }

    private Map<Long, IBatchDirectoryPort.BatchDetails> findBatchDetails(List<Long> batchIds) {
        return batchIds.isEmpty() ? Map.of() : batchDirectory.findDetails(batchIds);
    }

    private org.springframework.data.domain.Page<OrderResponse> enrichBatchDetails(
            org.springframework.data.domain.Page<OrderResponse> responses,
            Map<Long, IBatchDirectoryPort.BatchDetails> details) {
        return responses.map(response -> enrichBatchDetails(response, details));
    }

    private OrderResponse enrichBatchDetails(
            OrderResponse response, Map<Long, IBatchDirectoryPort.BatchDetails> details) {
        List<OrderItemResponse> items = response.items().stream().map(item -> {
            IBatchDirectoryPort.BatchDetails batch = details.get(item.batchId());
            return batch == null ? item : new OrderItemResponse(item.id(), item.batchId(), item.quantity(),
                    item.unitPrice(), item.subtotal(), batch.title(), batch.imageUrl());
        }).toList();
        return new OrderResponse(response.id(), response.orderCode(), response.customerId(), response.storeId(),
                response.itemCount(), response.totalAmount(), response.commissionRate(), response.commissionAmount(),
                response.storeEarning(), response.pickupStart(), response.pickupEnd(), response.pickupCode(),
                response.status(), response.paymentStatus(), response.cancelReason(), response.paymentExpiresAt(),
                response.completedAt(), response.createdAt(), response.reservationId(), response.aggregateVersion(),
                items, response.customerName(), response.customerPhone(), response.paymentMethod());
    }

    public OrderResponse toResponse(OrderEntity o) {
        List<OrderItemEntity> itemEntities = orderItemRepository.findByOrderId(o.getId());
        List<OrderItemResponse> itemResponses = itemEntities.stream()
                .map(i -> new OrderItemResponse(i.getId(), i.getBatchId(), i.getQuantity(), i.getUnitPrice(), i.getSubtotal()))
                .toList();

        return new OrderResponse(
                o.getId(),
                o.getOrderCode(),
                o.getCustomerId(),
                o.getStoreId(),
                o.getItemCount(),
                o.getTotalAmount(),
                o.getCommissionRate(),
                o.getCommissionAmount(),
                o.getStoreEarning(),
                o.getPickupStart(),
                o.getPickupEnd(),
                o.getPaymentStatus() != null && o.getPaymentStatus().isPaid() ? o.getPickupCode() : null,
                o.getStatus() != null ? o.getStatus().name() : null,
                o.getPaymentStatus() != null ? o.getPaymentStatus().name() : null,
                o.getCancelReason(),
                o.getPaymentExpiresAt(),
                o.getCompletedAt(),
                o.getCreatedAt(),
                o.getReservationId(),
                o.getAggregateVersion(),
                itemResponses);
    }
}
