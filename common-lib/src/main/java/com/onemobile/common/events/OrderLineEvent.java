package com.onemobile.common.events;

import java.math.BigDecimal;

/** A single device line within an order event payload. */
public record OrderLineEvent(
        String sku,
        String brand,
        int quantity,
        BigDecimal unitPrice
) {}
