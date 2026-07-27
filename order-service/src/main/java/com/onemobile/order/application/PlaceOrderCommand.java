package com.onemobile.order.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Application command to place an order (already authenticated/authorized at the API layer). */
public record PlaceOrderCommand(
        UUID customerId,
        String currency,
        String paymentMethodToken,
        List<Line> lines
) {
    public record Line(String sku, String brand, int quantity, BigDecimal unitPrice) {}
}
