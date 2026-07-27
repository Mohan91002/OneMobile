package com.onemobile.common.messaging;

/**
 * Canonical Kafka topic names, versioned with a {@code .vN} suffix. Messages are keyed by
 * {@code orderId} so all events for one order land on the same partition (ordering guarantee).
 * The dead-letter topic convention is {@code <topic>.DLT}.
 */
public final class Topics {

    private Topics() {}

    public static final String ORDER_CREATED       = "orders.order-created.v1";
    public static final String PROCESS_PAYMENT     = "orders.process-payment.v1";
    public static final String INVENTORY_RESERVED  = "orders.inventory-reserved.v1";

    public static final String PAYMENT_PROCESSED   = "payments.payment-processed.v1";
    public static final String PAYMENT_FAILED      = "payments.payment-failed.v1";

    /** Dead-letter suffix appended by the Kafka error handler. */
    public static final String DLT_SUFFIX = ".DLT";
}
