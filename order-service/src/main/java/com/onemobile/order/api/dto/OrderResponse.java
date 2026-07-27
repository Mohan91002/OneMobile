package com.onemobile.order.api.dto;

import com.onemobile.order.domain.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Outbound order representation. */
public record OrderResponse(
        UUID orderId,
        UUID customerId,
        String status,
        String currency,
        BigDecimal totalAmount,
        String failureReason,
        List<Line> lines,
        Instant createdAt,
        Instant updatedAt
) {
    public record Line(String sku, String brand, int quantity, BigDecimal unitPrice) {}

    public static OrderResponse from(Order o) {
        List<Line> lines = o.getLines().stream()
                .map(l -> new Line(l.getSku(), l.getBrand(), l.getQuantity(), l.getUnitPrice()))
                .toList();
        return new OrderResponse(o.getId(), o.getCustomerId(), o.getStatus().name(),
                o.getCurrency(), o.getTotalAmount(), o.getFailureReason(), lines,
                o.getCreatedAt(), o.getUpdatedAt());
    }
}
