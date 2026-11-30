package com.foodrescue.finance.infrastructure.adapter.out.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_reconciliations")
public class PaymentReconciliationEntity {
    @Id
    @Column(name = "payment_id")
    private Long paymentId;

    @Column(name = "state")
    private String state;

    @Column(name = "attempts")
    private int attempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_code")
    private String lastCode;

    @Column(name = "claim_token")
    private UUID claimToken;

    @Column(name = "claim_until")
    private Instant claimUntil;

    public Long getPaymentId() { return paymentId; }

    public void setPaymentId(Long value) { paymentId = value; }

    public String getState() { return state; }

    public void setState(String value) { state = value; }

    public int getAttempts() { return attempts; }

    public void setAttempts(int value) { attempts = value; }

    public Instant getNextAttemptAt() { return nextAttemptAt; }

    public void setNextAttemptAt(Instant value) { nextAttemptAt = value; }

    public Instant getLastCheckedAt() { return lastCheckedAt; }

    public void setLastCheckedAt(Instant value) { lastCheckedAt = value; }

    public String getLastCode() { return lastCode; }

    public void setLastCode(String value) { lastCode = value; }

    public UUID getClaimToken() { return claimToken; }

    public void setClaimToken(UUID value) { claimToken = value; }

    public Instant getClaimUntil() { return claimUntil; }

    public void setClaimUntil(Instant value) { claimUntil = value; }

}
