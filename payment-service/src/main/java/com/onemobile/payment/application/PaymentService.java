package com.onemobile.payment.application;

import com.onemobile.common.events.PaymentFailedEvent;
import com.onemobile.common.events.PaymentFailedEvent.FailureReason;
import com.onemobile.common.events.PaymentProcessedEvent;
import com.onemobile.common.events.ProcessPaymentCommand;
import com.onemobile.common.messaging.Topics;
import com.onemobile.payment.domain.Payment;
import com.onemobile.payment.infrastructure.messaging.OutboxWriter;
import com.onemobile.payment.infrastructure.persistence.PaymentRepository;
import com.onemobile.payment.infrastructure.persistence.ProcessedEvent;
import com.onemobile.payment.infrastructure.persistence.ProcessedEventRepository;
import com.onemobile.payment.infrastructure.psp.PaymentGatewayClient;
import com.onemobile.payment.infrastructure.psp.PspChargeResult;
import com.onemobile.payment.infrastructure.psp.PspUnavailableException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Application service that fulfils a {@link ProcessPaymentCommand}: it charges the PSP and emits
 * the payment reply event via the Transactional Outbox, all in one DB transaction so the payment
 * state and the outbound event commit atomically.
 *
 * <p>Idempotency is twofold: the UNIQUE {@code order_id} means at most one payment per order, and
 * the {@link ProcessedEvent} ledger dedupes redelivered commands (at-least-once Kafka) for
 * exactly-once <em>effect</em>.
 *
 * <p><b>Transient PSP outage:</b> a {@link PspUnavailableException} is deliberately NOT caught so
 * it propagates to the Kafka listener, which redelivers with backoff; the payment stays PENDING
 * and no terminal FAILED is persisted (see docs/ARCHITECTURE.md §11).
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final ProcessedEventRepository processedEvents;
    private final PaymentGatewayClient psp;
    private final OutboxWriter outbox;

    private final Counter paymentsCaptured;
    private final Counter paymentsDeclined;

    public PaymentService(PaymentRepository payments, ProcessedEventRepository processedEvents,
                          PaymentGatewayClient psp, OutboxWriter outbox, MeterRegistry meters) {
        this.payments = payments;
        this.processedEvents = processedEvents;
        this.psp = psp;
        this.outbox = outbox;
        this.paymentsCaptured = Counter.builder("payments.captured").register(meters);
        this.paymentsDeclined = Counter.builder("payments.declined").register(meters);
    }

    @Transactional
    public void process(ProcessPaymentCommand cmd) {
        // Idempotency: skip if we already have a payment for this order or already saw this event.
        if (payments.findByOrderId(cmd.orderId()).isPresent()
                || processedEvents.existsById(cmd.eventId())) {
            log.info("Skipping duplicate ProcessPayment for order {} (event {})",
                    cmd.orderId(), cmd.eventId());
            return;
        }

        Payment payment = Payment.initiate(cmd.orderId(), cmd.customerId(), cmd.amount(), cmd.currency());
        payments.save(payment);

        // NOTE: a thrown PspUnavailableException PROPAGATES — the Kafka listener retries later and
        // the payment stays PENDING. We do NOT persist FAILED for a transient outage.
        PspChargeResult result = psp.charge(
                cmd.orderId(), cmd.amount(), cmd.currency(), cmd.paymentMethodToken());

        String key = cmd.orderId().toString();
        if (result.approved()) {
            payment.capture(result.pspReference());
            payments.save(payment);
            outbox.append(Topics.PAYMENT_PROCESSED, key, new PaymentProcessedEvent(
                    UUID.randomUUID(), Instant.now(), MDC.get("traceId"),
                    payment.getOrderId(), payment.getId(), payment.getPspReference(),
                    payment.getAmount(), payment.getCurrency()));
            paymentsCaptured.increment();
            log.info("Payment {} CAPTURED for order {} (ref {})",
                    payment.getId(), payment.getOrderId(), payment.getPspReference());
        } else {
            payment.fail(result.declineReason());
            payments.save(payment);
            outbox.append(Topics.PAYMENT_FAILED, key, new PaymentFailedEvent(
                    UUID.randomUUID(), Instant.now(), MDC.get("traceId"),
                    payment.getOrderId(), payment.getId(),
                    FailureReason.DECLINED, result.declineReason()));
            paymentsDeclined.increment();
            log.info("Payment {} DECLINED for order {}: {}",
                    payment.getId(), payment.getOrderId(), result.declineReason());
        }

        processedEvents.save(new ProcessedEvent(cmd.eventId()));
    }
}
