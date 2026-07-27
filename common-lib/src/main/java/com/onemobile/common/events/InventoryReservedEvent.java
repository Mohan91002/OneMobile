package com.onemobile.common.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published on {@code orders.inventory-reserved.v1} when stock is held for an order.
 * This step is compensatable (release on saga failure). Mirrors
 * {@code docs/schemas/InventoryReserved.avsc}.
 */
public record InventoryReservedEvent(
        UUID eventId,
        Instant occurredAt,
        String traceId,
        UUID orderId,
        UUID reservationId,
        List<ReservedItem> reservedItems
) implements DomainEvent {

    @Override
    public String eventType() {
        return "InventoryReserved";
    }

    public record ReservedItem(String sku, int quantity) {}
}
