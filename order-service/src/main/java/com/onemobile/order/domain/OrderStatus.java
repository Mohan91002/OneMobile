package com.onemobile.order.domain;

/**
 * The Order lifecycle, which doubles as the orchestration Saga state machine:
 *
 * <pre>
 * CREATED ─▶ INVENTORY_RESERVED ─▶ PAYMENT_PENDING ─▶ CONFIRMED
 *    │              │                      │
 *    │              │                      └─(PaymentFailed)─▶ COMPENSATING ─▶ CANCELLED
 *    │              └─(ReservationFailed)──────────────────▶ CANCELLED
 *    └─(validation fail)──────────────────────────────────▶ FAILED
 * </pre>
 */
public enum OrderStatus {
    CREATED,
    INVENTORY_RESERVED,
    PAYMENT_PENDING,
    CONFIRMED,
    COMPENSATING,
    CANCELLED,
    FAILED
}
