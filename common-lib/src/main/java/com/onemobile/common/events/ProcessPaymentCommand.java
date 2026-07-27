package com.onemobile.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Command issued by the Order saga orchestrator on {@code orders.process-payment.v1}
 * asking Payment Service to charge. {@code idempotencyKey} equals the orderId to guarantee
 * exactly-once charge effect. Mirrors {@code docs/schemas/ProcessPayment.avsc}.
 */
public record ProcessPaymentCommand(
        UUID eventId,
        Instant occurredAt,
        String traceId,
        UUID orderId,
        UUID customerId,
        String currency,
        BigDecimal amount,
        String paymentMethodToken,
        String idempotencyKey
) implements DomainEvent {

    @Override
    public String eventType() {
        return "ProcessPayment";
    }
}
