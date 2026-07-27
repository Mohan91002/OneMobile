package com.onemobile.payment.infrastructure.psp;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Simulated adapter to an external Payment Service Provider (PSP), wrapped in the standard
 * Resilience4j stack so a flaky downstream cannot take the service down:
 *
 * <ul>
 *   <li>{@link CircuitBreaker} — trips open after a burst of PSP failures, failing fast until the
 *       downstream recovers (config: {@code resilience4j.circuitbreaker.instances.psp}).</li>
 *   <li>{@link Retry} — retries transient {@link PspUnavailableException}s with exponential
 *       backoff (config: {@code resilience4j.retry.instances.psp}).</li>
 *   <li>{@link Bulkhead} — a semaphore capping concurrent in-flight charges so a slow PSP cannot
 *       exhaust the thread pool (config: {@code resilience4j.bulkhead.instances.psp}).</li>
 * </ul>
 *
 * <p><b>Simulation rules</b> (driven by the {@code paymentMethodToken}):
 * <ul>
 *   <li>token contains {@code "declined"} → business decline (returned, NOT thrown);</li>
 *   <li>token contains {@code "pspdown"}  → throws {@link PspUnavailableException} (transient) to
 *       exercise the retry + circuit breaker;</li>
 *   <li>otherwise → approved with a random PSP reference.</li>
 * </ul>
 */
@Component
public class PaymentGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentGatewayClient.class);

    @CircuitBreaker(name = "psp", fallbackMethod = "chargeFallback")
    @Retry(name = "psp")
    @Bulkhead(name = "psp", type = Bulkhead.Type.SEMAPHORE)
    public PspChargeResult charge(UUID orderId, BigDecimal amount, String currency,
                                  String paymentMethodToken) {
        String token = paymentMethodToken == null ? "" : paymentMethodToken;

        if (token.contains("pspdown")) {
            // Transient outage — retryable; exercised by the retry + circuit breaker.
            log.warn("PSP unavailable while charging order {}", orderId);
            throw new PspUnavailableException("PSP temporarily unavailable for order " + orderId);
        }
        if (token.contains("declined")) {
            // Business decline — a terminal outcome, returned rather than thrown.
            log.info("PSP declined charge for order {}", orderId);
            return PspChargeResult.declined("Card declined by issuer");
        }

        String pspReference = "PSP-" + UUID.randomUUID();
        log.info("PSP approved charge {} {} for order {} (ref {})",
                amount, currency, orderId, pspReference);
        return PspChargeResult.approved(pspReference);
    }

    /**
     * Invoked by Resilience4j when the circuit is OPEN or the retry budget is exhausted. We
     * deliberately re-throw {@link PspUnavailableException} rather than returning a declined
     * result: a transient outage must NOT be persisted as a terminal payment failure. Re-throwing
     * lets the exception propagate to the Kafka consumer, which redelivers the command later while
     * the saga stays PAYMENT_PENDING. This deferral matches docs/ARCHITECTURE.md §11.
     */
    @SuppressWarnings("unused")   // referenced by name from @CircuitBreaker(fallbackMethod=...)
    private PspChargeResult chargeFallback(UUID orderId, BigDecimal amount, String currency,
                                           String paymentMethodToken, Throwable t) {
        log.warn("PSP charge for order {} falling back (circuit open / retries exhausted): {}",
                orderId, t.getMessage());
        throw new PspUnavailableException("PSP unavailable (fallback) for order " + orderId, t);
    }
}
