package com.onemobile.order.infrastructure.messaging;

import com.onemobile.common.messaging.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Kafka topology + consumer error handling.
 *
 * <p><b>Retry + DLQ:</b> transient failures are retried with exponential backoff; after the
 * budget is exhausted (or immediately for {@link NonRetryableException}/deserialization errors)
 * the record is published to {@code <topic>.DLT} by the {@link DeadLetterPublishingRecoverer}.
 *
 * <p>Topics are auto-created on startup by {@code KafkaAdmin} from the {@link NewTopic} beans
 * below (dev convenience; in production topics are provisioned by infra-as-code).
 */
@Configuration
public class KafkaConfig {

    // --- Produced topics ---
    @Bean NewTopic orderCreatedTopic()      { return partitioned(Topics.ORDER_CREATED); }
    @Bean NewTopic inventoryReservedTopic() { return partitioned(Topics.INVENTORY_RESERVED); }
    @Bean NewTopic processPaymentTopic()    { return partitioned(Topics.PROCESS_PAYMENT); }

    // --- Consumed topics + their dead-letter topics ---
    @Bean NewTopic paymentProcessedTopic()    { return partitioned(Topics.PAYMENT_PROCESSED); }
    @Bean NewTopic paymentProcessedDltTopic() { return dlt(Topics.PAYMENT_PROCESSED); }
    @Bean NewTopic paymentFailedTopic()       { return partitioned(Topics.PAYMENT_FAILED); }
    @Bean NewTopic paymentFailedDltTopic()    { return dlt(Topics.PAYMENT_FAILED); }

    /** Consumer error handler: 3 retries (1s, 2s, 4s) then route to {@code <topic>.DLT}. */
    @Bean
    public DefaultErrorHandler errorHandler(KafkaTemplate<String, String> template) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                template,
                (record, ex) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, 0));

        // Exponential backoff bounded to 3 retries: waits 1s, 2s, 4s (sum 7s) then STOP -> DLT.
        // (ExponentialBackOffWithMaxRetries only exists in Spring 6.2+/Boot 3.4+; this is the
        //  version-safe equivalent for Boot 3.3.x / Spring 6.1.)
        ExponentialBackOff backoff = new ExponentialBackOff(1_000L, 2.0);
        backoff.setMaxInterval(10_000L);
        backoff.setMaxElapsedTime(7_000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backoff);
        handler.addNotRetryableExceptions(NonRetryableException.class, DeserializationException.class);
        return handler;
    }

    private static NewTopic partitioned(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    private static NewTopic dlt(String name) {
        return TopicBuilder.name(name + Topics.DLT_SUFFIX).partitions(1).replicas(1).build();
    }
}
