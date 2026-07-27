package com.onemobile.payment.infrastructure.messaging;

/**
 * Marks a message as a poison pill: a permanent (non-transient) failure such as a malformed
 * payload or a business rule that will never pass on retry. The Kafka error handler routes these
 * straight to the DLT instead of wasting retries.
 */
public class NonRetryableException extends RuntimeException {
    public NonRetryableException(String message, Throwable cause) {
        super(message, cause);
    }
}
