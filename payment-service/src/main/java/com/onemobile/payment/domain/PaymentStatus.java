package com.onemobile.payment.domain;

/**
 * Payment lifecycle:
 *
 * <pre>
 * PENDING ─▶ CAPTURED        (PSP approved the charge)
 *    └─────▶ FAILED          (PSP declined the charge)
 * </pre>
 *
 * <p>A transient PSP outage does <em>not</em> move the payment to FAILED — the charge attempt is
 * retried by the Kafka consumer while the payment stays PENDING (see {@code ARCHITECTURE.md §11}).
 */
public enum PaymentStatus {
    PENDING,
    CAPTURED,
    FAILED
}
