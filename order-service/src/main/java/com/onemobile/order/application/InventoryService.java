package com.onemobile.order.application;

import com.onemobile.order.domain.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Local inventory reservation within the Ordering context (kept in-process for the reference
 * skeleton). The forward action {@link #reserve} is compensatable by {@link #release}, which the
 * saga invokes if payment later fails.
 *
 * <p>In production this would be its own bounded context/service; the saga would then reserve via
 * an event/command exactly as it does for payment.
 */
@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    /** @return a reservation id if stock could be held. */
    public UUID reserve(Order order) {
        // Real impl: atomic decrement of available stock per SKU with a hold/TTL.
        UUID reservationId = UUID.randomUUID();
        log.info("Reserved inventory for order {} -> reservation {}", order.getId(), reservationId);
        return reservationId;
    }

    /** Compensating action: give the held stock back. Must be idempotent. */
    public void release(UUID reservationId) {
        if (reservationId == null) {
            return;
        }
        log.info("Released inventory reservation {} (compensation)", reservationId);
    }
}
