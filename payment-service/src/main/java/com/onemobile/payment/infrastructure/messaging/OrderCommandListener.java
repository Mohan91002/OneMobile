package com.onemobile.payment.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onemobile.common.events.ProcessPaymentCommand;
import com.onemobile.common.messaging.Topics;
import com.onemobile.payment.application.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@link ProcessPaymentCommand}s issued by the Order saga and drives the charge.
 * Malformed payloads become {@link NonRetryableException} so the error handler routes them
 * straight to the DLT rather than retrying forever; a transient PSP outage surfaces as a
 * {@code PspUnavailableException} (retryable) so the record is redelivered with backoff.
 */
@Component
public class OrderCommandListener {

    private static final Logger log = LoggerFactory.getLogger(OrderCommandListener.class);

    private final PaymentService paymentService;
    private final ObjectMapper mapper;

    public OrderCommandListener(PaymentService paymentService, ObjectMapper mapper) {
        this.paymentService = paymentService;
        this.mapper = mapper;
    }

    @KafkaListener(topics = Topics.PROCESS_PAYMENT, groupId = "payment-service")
    public void onProcessPayment(String payload) {
        ProcessPaymentCommand cmd = parse(payload);
        log.debug("Received ProcessPayment for order {}", cmd.orderId());
        paymentService.process(cmd);
    }

    private ProcessPaymentCommand parse(String payload) {
        try {
            return mapper.readValue(payload, ProcessPaymentCommand.class);
        } catch (Exception e) {
            throw new NonRetryableException("Malformed ProcessPaymentCommand payload", e);
        }
    }
}
