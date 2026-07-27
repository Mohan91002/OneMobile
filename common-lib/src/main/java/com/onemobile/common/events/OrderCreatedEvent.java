package com.onemobile.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published on {@code orders.order-created.v1} once an order is persisted (status CREATED).
 * Mirrors {@code docs/schemas/OrderCreated.avsc}.
 */
public record OrderCreatedEvent(
        UUID eventId,
        Instant occurredAt,
        String traceId,
        UUID orderId,
        UUID customerId,
        String currency,
        BigDecimal totalAmount,
        List<OrderLineEvent> lines,
        String paymentMethodToken
) implements DomainEvent {

    @Override
    public String eventType() {
        return "OrderCreated";
    }
}
