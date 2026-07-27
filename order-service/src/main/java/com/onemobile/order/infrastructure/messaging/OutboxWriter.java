package com.onemobile.order.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.onemobile.common.events.DomainEvent;
import com.onemobile.order.infrastructure.persistence.OutboxEntity;
import com.onemobile.order.infrastructure.persistence.OutboxRepository;
import org.springframework.stereotype.Component;

/**
 * Appends domain events to the Outbox table. MUST be called from within the same
 * {@code @Transactional} boundary as the aggregate change so the state change and the event are
 * committed atomically.
 */
@Component
public class OutboxWriter {

    private final OutboxRepository outbox;
    private final ObjectMapper mapper;

    public OutboxWriter(OutboxRepository outbox, ObjectMapper mapper) {
        this.outbox = outbox;
        this.mapper = mapper;
    }

    public void append(String topic, String aggregateId, DomainEvent event) {
        try {
            String payload = mapper.writeValueAsString(event);
            outbox.save(new OutboxEntity("Order", aggregateId, event.eventType(), topic, payload));
        } catch (JsonProcessingException e) {
            // Serialization failures are programming errors — fail the transaction loudly.
            throw new IllegalStateException("Failed to serialize event " + event.eventType(), e);
        }
    }
}
