package com.onemobile.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Published on {@code payments.payment-processed.v1} when a charge succeeds.
 * Mirrors {@code docs/schemas/PaymentProcessed.avsc}.
 */
public record PaymentProcessedEvent(
        UUID eventId,
        Instant occurredAt,
        String traceId,
        UUID orderId,
        UUID paymentId,
        String pspReference,
        BigDecimal amount,
        String currency
) implements DomainEvent {

    @Override
    public String eventType() {
        return "PaymentProcessed";
    }
}
