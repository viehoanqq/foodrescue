package com.foodrescue.finance.infrastructure.adapter.out.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_inquiry_attempts")
public class PaymentInquiryAttemptEntity {
    @Id
    @Column(name = "request_id")
    private UUID requestId;

    @Column(name = "payment_id")
    private Long paymentId;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "requested_at")
    private Instant requestedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "outcome")
    private String outcome;

    @Column(name = "result_code")
    private String resultCode;

    @Column(name = "gateway_status")
    private String gatewayStatus;

    public UUID getRequestId() { return requestId; }

    public void setRequestId(UUID value) { requestId = value; }

    public Long getPaymentId() { return paymentId; }

    public void setPaymentId(Long value) { paymentId = value; }

    public Long getActorId() { return actorId; }

    public void setActorId(Long value) { actorId = value; }

    public Instant getRequestedAt() { return requestedAt; }

    public void setRequestedAt(Instant value) { requestedAt = value; }

    public Instant getCompletedAt() { return completedAt; }

    public void setCompletedAt(Instant value) { completedAt = value; }

    public String getOutcome() { return outcome; }

    public void setOutcome(String value) { outcome = value; }

    public String getResultCode() { return resultCode; }

    public void setResultCode(String value) { resultCode = value; }

    public String getGatewayStatus() { return gatewayStatus; }

    public void setGatewayStatus(String value) { gatewayStatus = value; }

}
