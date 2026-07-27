package com.onemobile.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Common contract shared by every cross-service event. The envelope fields
 * ({@code eventId}, {@code occurredAt}, {@code traceId}) live inline on each event so the
 * JSON wire format matches the Avro schemas in {@code docs/schemas/}.
 *
 * <p>Consumers dedupe on {@link #eventId()} to achieve exactly-once <em>effect</em> over an
 * at-least-once delivery guarantee.
 */
public interface DomainEvent {

    /** Globally unique id for this event instance — the idempotency/dedup key. */
    UUID eventId();

    /** When the event actually happened (producer clock). */
    Instant occurredAt();

    /** W3C trace id for correlation across the whole saga; may be null if untraced. */
    String traceId();

    /** Stable logical name, e.g. {@code "OrderCreated"} — used for routing/logging. */
    String eventType();
}
