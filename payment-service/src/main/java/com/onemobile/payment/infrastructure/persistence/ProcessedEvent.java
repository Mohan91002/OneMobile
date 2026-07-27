package com.onemobile.payment.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Inbound idempotency ledger. A consumed event's {@code eventId} is recorded here inside the
 * same transaction that applies its effect; a duplicate delivery (at-least-once Kafka) is
 * detected and skipped, giving exactly-once <em>effect</em>.
 */
@Entity
@Table(name = "processed_event")
public class ProcessedEvent {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "consumed_at", nullable = false)
    private Instant consumedAt;

    protected ProcessedEvent() { }

    public ProcessedEvent(UUID eventId) {
        this.eventId = eventId;
        this.consumedAt = Instant.now();
    }

    public UUID getEventId() { return eventId; }
}
