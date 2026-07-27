package com.onemobile.order.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/** Inbound payload for placing an order. Validated by Bean Validation before it reaches the saga. */
public record PlaceOrderRequest(
        @NotEmpty(message = "at least one item is required")
        @Valid List<Item> items,

        @NotBlank String paymentMethodToken,

        String currency
) {
    public String currencyOrDefault() {
        return (currency == null || currency.isBlank()) ? "USD" : currency;
    }

    public record Item(
            @NotBlank String sku,
            @NotBlank String brand,
            @Min(1) int quantity,
            @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal unitPrice
    ) {}
}
