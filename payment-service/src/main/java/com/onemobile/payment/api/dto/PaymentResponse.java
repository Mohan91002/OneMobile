package com.onemobile.payment.api.dto;

import com.onemobile.payment.domain.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Outbound payment representation. */
public record PaymentResponse(
        UUID paymentId,
        UUID orderId,
        UUID customerId,
        String status,
        BigDecimal amount,
        String currency,
        String pspReference,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getOrderId(), p.getCustomerId(),
                p.getStatus().name(), p.getAmount(), p.getCurrency(),
                p.getPspReference(), p.getFailureReason(),
                p.getCreatedAt(), p.getUpdatedAt());
    }
}
