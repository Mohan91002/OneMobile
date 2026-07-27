package com.onemobile.order.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Order aggregate root. All state transitions go through the methods below so aggregate
 * invariants (valid status transitions, non-empty lines, consistent total) are enforced in one
 * place. The {@link OrderStatus} field also represents the current Saga step.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount;

    @Column(name = "payment_method_token", nullable = false)
    private String paymentMethodToken;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "failure_reason")
    private String failureReason;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "order_id", nullable = false)
    private List<OrderLine> lines = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic locking guards against concurrent saga updates. */
    @Version
    private long version;

    protected Order() { }   // JPA

    public static Order create(UUID customerId, String currency, String paymentMethodToken,
                               List<OrderLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one line");
        }
        Order o = new Order();
        o.id = UUID.randomUUID();
        o.customerId = customerId;
        o.currency = currency;
        o.paymentMethodToken = paymentMethodToken;
        o.lines = new ArrayList<>(lines);
        o.totalAmount = lines.stream().map(OrderLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        o.status = OrderStatus.CREATED;
        o.createdAt = Instant.now();
        o.updatedAt = o.createdAt;
        return o;
    }

    // --- Saga transitions (each validates the source state) ---

    public void markInventoryReserved(UUID reservationId) {
        transitionFrom(OrderStatus.CREATED, OrderStatus.INVENTORY_RESERVED);
        this.reservationId = reservationId;
    }

    public void markPaymentPending() {
        transitionFrom(OrderStatus.INVENTORY_RESERVED, OrderStatus.PAYMENT_PENDING);
    }

    public void confirm() {
        transitionFrom(OrderStatus.PAYMENT_PENDING, OrderStatus.CONFIRMED);
    }

    public void beginCompensation(String reason) {
        // payment failed while pending -> compensate
        transitionFrom(OrderStatus.PAYMENT_PENDING, OrderStatus.COMPENSATING);
        this.failureReason = reason;
    }

    public void cancel(String reason) {
        // reachable from COMPENSATING (post-compensation) or INVENTORY_RESERVED (reservation issue)
        if (status != OrderStatus.COMPENSATING
                && status != OrderStatus.INVENTORY_RESERVED
                && status != OrderStatus.CREATED) {
            throw new IllegalStateException("Cannot cancel from " + status);
        }
        this.failureReason = reason;
        touch(OrderStatus.CANCELLED);
    }

    public void fail(String reason) {
        this.failureReason = reason;
        touch(OrderStatus.FAILED);
    }

    private void transitionFrom(OrderStatus expected, OrderStatus next) {
        if (this.status != expected) {
            throw new IllegalStateException(
                    "Invalid transition: expected %s but was %s".formatted(expected, this.status));
        }
        touch(next);
    }

    private void touch(OrderStatus next) {
        this.status = next;
        this.updatedAt = Instant.now();
    }

    public UUID getId()               { return id; }
    public UUID getCustomerId()       { return customerId; }
    public OrderStatus getStatus()    { return status; }
    public String getCurrency()       { return currency; }
    public BigDecimal getTotalAmount(){ return totalAmount; }
    public String getPaymentMethodToken() { return paymentMethodToken; }
    public UUID getReservationId()    { return reservationId; }
    public String getFailureReason()  { return failureReason; }
    public List<OrderLine> getLines() { return List.copyOf(lines); }
    public Instant getCreatedAt()     { return createdAt; }
    public Instant getUpdatedAt()     { return updatedAt; }
    public long getVersion()          { return version; }
}
