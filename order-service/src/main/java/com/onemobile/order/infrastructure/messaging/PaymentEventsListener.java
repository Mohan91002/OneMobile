package com.onemobile.order.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onemobile.common.events.PaymentFailedEvent;
import com.onemobile.common.events.PaymentProcessedEvent;
import com.onemobile.common.messaging.Topics;
import com.onemobile.order.application.saga.OrderSagaOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes the payment reply events and drives the saga forward (confirm) or into compensation
 * (cancel). Malformed payloads become {@link NonRetryableException} so the error handler routes
 * them straight to the DLT rather than retrying forever.
 */
@Component
public class PaymentEventsListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventsListener.class);

    private final OrderSagaOrchestrator saga;
    private final ObjectMapper mapper;

    public PaymentEventsListener(OrderSagaOrchestrator saga, ObjectMapper mapper) {
        this.saga = saga;
        this.mapper = mapper;
    }

    @KafkaListener(topics = Topics.PAYMENT_PROCESSED, groupId = "order-service")
    public void onPaymentProcessed(String payload) {
        PaymentProcessedEvent evt = parse(payload, PaymentProcessedEvent.class);
        log.debug("Received PaymentProcessed for order {}", evt.orderId());
        saga.handlePaymentProcessed(evt);
    }

    @KafkaListener(topics = Topics.PAYMENT_FAILED, groupId = "order-service")
    public void onPaymentFailed(String payload) {
        PaymentFailedEvent evt = parse(payload, PaymentFailedEvent.class);
        log.debug("Received PaymentFailed for order {}", evt.orderId());
        saga.handlePaymentFailed(evt);
    }

    private <T> T parse(String payload, Class<T> type) {
        try {
            return mapper.readValue(payload, type);
        } catch (Exception e) {
            throw new NonRetryableException("Malformed " + type.getSimpleName() + " payload", e);
        }
    }
}
