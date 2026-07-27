package com.onemobile.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Published on {@code payments.payment-failed.v1} when a charge is declined or the PSP errors.
 * Triggers saga compensation in Order Service. Mirrors {@code docs/schemas/PaymentFailed.avsc}.
 */
public record PaymentFailedEvent(
        UUID eventId,
        Instant occurredAt,
        String traceId,
        UUID orderId,
        UUID paymentId,
        FailureReason reason,
        String detail
) implements DomainEvent {

    @Override
    public String eventType() {
        return "PaymentFailed";
    }

    public enum FailureReason {
        DECLINED, INSUFFICIENT_FUNDS, FRAUD_SUSPECTED, PSP_UNAVAILABLE, TIMEOUT
    }
}
