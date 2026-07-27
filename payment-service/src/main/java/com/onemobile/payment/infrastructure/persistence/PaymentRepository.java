package com.onemobile.payment.infrastructure.persistence;

import com.onemobile.payment.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /** One payment per order (UNIQUE order_id) — the lookup backing charge idempotency. */
    Optional<Payment> findByOrderId(UUID orderId);
}
