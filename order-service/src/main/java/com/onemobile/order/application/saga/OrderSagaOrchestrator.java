package com.onemobile.order.application.saga;

import com.onemobile.common.events.InventoryReservedEvent;
import com.onemobile.common.events.OrderCreatedEvent;
import com.onemobile.common.events.OrderLineEvent;
import com.onemobile.common.events.PaymentFailedEvent;
import com.onemobile.common.events.PaymentProcessedEvent;
import com.onemobile.common.events.ProcessPaymentCommand;
import com.onemobile.common.messaging.Topics;
import com.onemobile.order.application.InventoryService;
import com.onemobile.order.application.PlaceOrderCommand;
import com.onemobile.order.domain.Order;
import com.onemobile.order.domain.OrderLine;
import com.onemobile.order.infrastructure.messaging.OutboxWriter;
import com.onemobile.order.infrastructure.persistence.OrderRepository;
import com.onemobile.order.infrastructure.persistence.ProcessedEvent;
import com.onemobile.order.infrastructure.persistence.ProcessedEventRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Orchestration-based Saga coordinator for order placement. It owns the workflow and drives it
 * by emitting commands/events (via the Outbox) and reacting to reply events consumed from Kafka.
 *
 * <p>Forward path:  create → reserve inventory → request payment → confirm.<br>
 * Compensation:    payment failed → release inventory → cancel order.
 *
 * <p>Every mutation runs in a single DB transaction that also writes the Outbox row, so state and
 * events commit atomically. Inbound events are deduped via {@link ProcessedEvent} for
 * exactly-once effect.
 */
@Service
public class OrderSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaOrchestrator.class);

    private final OrderRepository orders;
    private final OutboxWriter outbox;
    private final InventoryService inventory;
    private final ProcessedEventRepository processedEvents;

    private final Counter ordersPlaced;
    private final Counter ordersConfirmed;
    private final Counter compensations;

    public OrderSagaOrchestrator(OrderRepository orders, OutboxWriter outbox,
                                 InventoryService inventory, ProcessedEventRepository processedEvents,
                                 MeterRegistry meters) {
        this.orders = orders;
        this.outbox = outbox;
        this.inventory = inventory;
        this.processedEvents = processedEvents;
        this.ordersPlaced    = Counter.builder("orders.placed").register(meters);
        this.ordersConfirmed = Counter.builder("orders.confirmed").register(meters);
        this.compensations   = Counter.builder("orders.saga.compensations").register(meters);
    }

    // ---------------------------------------------------------------- forward: place order

    /**
     * Step 1–3 of the saga, atomic: persist the order, reserve inventory, and enqueue the
     * OrderCreated / InventoryReserved events plus the ProcessPayment command. The order returns
     * in PAYMENT_PENDING; the actual charge happens asynchronously in Payment Service.
     */
    @Transactional
    public Order placeOrder(PlaceOrderCommand cmd) {
        List<OrderLine> lines = cmd.lines().stream()
                .map(l -> new OrderLine(l.sku(), l.brand(), l.quantity(), l.unitPrice()))
                .toList();

        Order order = Order.create(cmd.customerId(), cmd.currency(), cmd.paymentMethodToken(), lines);
        orders.save(order);

        // Step 2: reserve inventory (local, compensatable)
        UUID reservationId = inventory.reserve(order);
        order.markInventoryReserved(reservationId);

        String key = order.getId().toString();
        outbox.append(Topics.ORDER_CREATED, key, toOrderCreated(order));
        outbox.append(Topics.INVENTORY_RESERVED, key, toInventoryReserved(order, reservationId));

        // Step 3: request payment
        order.markPaymentPending();
        outbox.append(Topics.PROCESS_PAYMENT, key, toProcessPayment(order));

        orders.save(order);
        ordersPlaced.increment();
        log.info("Order {} placed; saga -> PAYMENT_PENDING", order.getId());
        return order;
    }

    // ---------------------------------------------------------------- reply: payment succeeded

    @Transactional
    public void handlePaymentProcessed(PaymentProcessedEvent evt) {
        if (alreadyProcessed(evt.eventId(), "PaymentProcessed", evt.orderId())) {
            return;
        }
        Order order = orders.findById(evt.orderId())
                .orElseThrow(() -> new IllegalStateException("Unknown order " + evt.orderId()));
        order.confirm();
        orders.save(order);
        processedEvents.save(new ProcessedEvent(evt.eventId()));
        ordersConfirmed.increment();
        log.info("Order {} CONFIRMED (paymentId={})", order.getId(), evt.paymentId());
    }

    // ---------------------------------------------------------------- reply: payment failed → compensate

    @Transactional
    public void handlePaymentFailed(PaymentFailedEvent evt) {
        if (alreadyProcessed(evt.eventId(), "PaymentFailed", evt.orderId())) {
            return;
        }
        Order order = orders.findById(evt.orderId())
                .orElseThrow(() -> new IllegalStateException("Unknown order " + evt.orderId()));

        String reason = evt.reason() + (evt.detail() != null ? " (" + evt.detail() + ")" : "");
        order.beginCompensation(reason);
        // Compensating action: release the earlier inventory reservation
        inventory.release(order.getReservationId());
        order.cancel("Payment failed: " + reason);

        orders.save(order);
        processedEvents.save(new ProcessedEvent(evt.eventId()));
        compensations.increment();
        log.warn("Order {} CANCELLED after payment failure: {}", order.getId(), reason);
    }

    // ---------------------------------------------------------------- helpers

    private boolean alreadyProcessed(UUID eventId, String type, UUID orderId) {
        if (processedEvents.existsById(eventId)) {
            log.debug("Skipping duplicate {} event {} for order {}", type, eventId, orderId);
            return true;
        }
        return false;
    }

    private static String traceId() {
        return MDC.get("traceId");
    }

    private OrderCreatedEvent toOrderCreated(Order o) {
        List<OrderLineEvent> lines = o.getLines().stream()
                .map(l -> new OrderLineEvent(l.getSku(), l.getBrand(), l.getQuantity(), l.getUnitPrice()))
                .toList();
        return new OrderCreatedEvent(UUID.randomUUID(), Instant.now(), traceId(),
                o.getId(), o.getCustomerId(), o.getCurrency(), o.getTotalAmount(),
                lines, o.getPaymentMethodToken());
    }

    private InventoryReservedEvent toInventoryReserved(Order o, UUID reservationId) {
        List<InventoryReservedEvent.ReservedItem> items = o.getLines().stream()
                .map(l -> new InventoryReservedEvent.ReservedItem(l.getSku(), l.getQuantity()))
                .toList();
        return new InventoryReservedEvent(UUID.randomUUID(), Instant.now(), traceId(),
                o.getId(), reservationId, items);
    }

    private ProcessPaymentCommand toProcessPayment(Order o) {
        return new ProcessPaymentCommand(UUID.randomUUID(), Instant.now(), traceId(),
                o.getId(), o.getCustomerId(), o.getCurrency(), o.getTotalAmount(),
                o.getPaymentMethodToken(),
                o.getId().toString());   // idempotencyKey == orderId
    }
}
