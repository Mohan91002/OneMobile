package com.onemobile.payment.infrastructure.psp;

/**
 * Transient failure talking to the Payment Service Provider (network error, 5xx, timeout, or an
 * open circuit breaker). This is <em>retryable</em>: it is listed in the Resilience4j
 * {@code retry-exceptions} for the {@code psp} instance and, when it escapes to the Kafka
 * consumer, triggers redelivery with backoff. It must never be persisted as a terminal
 * payment FAILED — the charge is simply re-attempted later.
 */
public class PspUnavailableException extends RuntimeException {

    public PspUnavailableException(String message) {
        super(message);
    }

    public PspUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
