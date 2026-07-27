package com.onemobile.payment.infrastructure.messaging;

import com.onemobile.payment.infrastructure.persistence.OutboxEntity;
import com.onemobile.payment.infrastructure.persistence.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Polling Transactional-Outbox relay. Every tick it locks a batch of unpublished rows
 * ({@code FOR UPDATE SKIP LOCKED}), publishes each to Kafka, and marks it SENT — all in one
 * transaction, so rows only flip to SENT once the broker has acknowledged.
 *
 * <p>Delivery is at-least-once (a crash after publish but before commit re-publishes on the next
 * tick); consumers dedupe on {@code eventId}. For zero polling latency, swap this for Debezium
 * CDC streaming the {@code outbox} table's WAL (see docs/ARCHITECTURE.md §8).
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(OutboxRepository outbox, KafkaTemplate<String, String> kafka) {
        this.outbox = outbox;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${onemobile.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPending() {
        List<OutboxEntity> batch = outbox.lockNextBatch(BATCH_SIZE);
        if (batch.isEmpty()) {
            return;
        }
        for (OutboxEntity event : batch) {
            try {
                // Block until the broker acks so we only mark SENT on confirmed delivery.
                kafka.send(event.getTopic(), event.getAggregateId(), event.getPayload())
                        .get(5, TimeUnit.SECONDS);
                event.markSent();
            } catch (Exception ex) {
                // Leave the row NEW; it will be retried next tick. Don't fail the whole batch.
                event.recordAttempt();
                log.warn("Outbox publish failed for {} (attempt {}): {}",
                        event.getId(), event.getAttempts(), ex.getMessage());
            }
        }
        // markSent()/recordAttempt() mutations flush on transaction commit.
    }
}
