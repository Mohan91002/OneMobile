package com.onemobile.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Payment aggregate root. All state transitions go through the methods below so the aggregate
 * invariants (valid status transitions, consistent timestamps) are enforced in one place.
 *
 * <p>The {@code orderId} column is {@code UNIQUE}: exactly one payment may exist per order, which
 * is what makes the charge idempotent — a duplicate {@code ProcessPayment} command cannot create a
 * second payment row.
 */
@Entity
@Table(name = "payment")
public class Payment {

    @Id
    private UUID id;

    /** One payment per order — UNIQUE constraint enforces idempotency of the charge. */
    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PaymentStatus status;

    /** Reference returned by the PSP on a successful capture; null until CAPTURED. */
    @Column(name = "psp_reference")
    private String pspReference;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic locking guards against concurrent updates. */
    @Version
    private long version;

    protected Payment() { }   // JPA

    public static Payment initiate(UUID orderId, UUID customerId, BigDecimal amount, String currency) {
        Payment p = new Payment();
        p.id = UUID.randomUUID();
        p.orderId = orderId;
        p.customerId = customerId;
        p.amount = amount;
        p.currency = currency;
        p.status = PaymentStatus.PENDING;
        p.createdAt = Instant.now();
        p.updatedAt = p.createdAt;
        return p;
    }

    // --- State transitions (each validates the source state) ---

    public void capture(String pspReference) {
        transitionFrom(PaymentStatus.PENDING, PaymentStatus.CAPTURED);
        this.pspReference = pspReference;
    }

    public void fail(String reason) {
        this.failureReason = reason;
        touch(PaymentStatus.FAILED);
    }

    private void transitionFrom(PaymentStatus expected, PaymentStatus next) {
        if (this.status != expected) {
            throw new IllegalStateException(
                    "Invalid transition: expected %s but was %s".formatted(expected, this.status));
        }
        touch(next);
    }

    private void touch(PaymentStatus next) {
        this.status = next;
        this.updatedAt = Instant.now();
    }

    public UUID getId()              { return id; }
    public UUID getOrderId()         { return orderId; }
    public UUID getCustomerId()      { return customerId; }
    public BigDecimal getAmount()    { return amount; }
    public String getCurrency()      { return currency; }
    public PaymentStatus getStatus() { return status; }
    public String getPspReference()  { return pspReference; }
    public String getFailureReason() { return failureReason; }
    public Instant getCreatedAt()    { return createdAt; }
    public Instant getUpdatedAt()    { return updatedAt; }
    public long getVersion()         { return version; }
}
