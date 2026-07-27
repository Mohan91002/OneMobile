package com.onemobile.payment.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional Outbox row. Inserted in the SAME database transaction as the business change,
 * then published to Kafka by {@code OutboxRelay}. This removes the dual-write problem: either
 * both the state change and the outbox row commit, or neither does.
 */
@Entity
@Table(name = "outbox")
public class OutboxEntity {

    public enum Status { NEW, SENT }

    @Id
    private UUID id;

    /** e.g. "Payment" — the aggregate that produced the event. */
    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    /** Aggregate id, also used as the Kafka message key (ordering per order). */
    @Column(name = "aggregate_id", nullable = false)
    private String aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String topic;

    /** Serialized JSON payload of the event. */
    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(nullable = false)
    private int attempts;

    protected OutboxEntity() { }

    public OutboxEntity(String aggregateType, String aggregateId, String eventType,
                        String topic, String payload) {
        this.id = UUID.randomUUID();
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.topic = topic;
        this.payload = payload;
        this.status = Status.NEW;
        this.createdAt = Instant.now();
        this.attempts = 0;
    }

    public void markSent() {
        this.status = Status.SENT;
        this.sentAt = Instant.now();
    }

    public void recordAttempt() {
        this.attempts++;
    }

    public UUID getId()            { return id; }
    public String getAggregateId() { return aggregateId; }
    public String getEventType()   { return eventType; }
    public String getTopic()       { return topic; }
    public String getPayload()     { return payload; }
    public Status getStatus()      { return status; }
    public int getAttempts()       { return attempts; }
}
