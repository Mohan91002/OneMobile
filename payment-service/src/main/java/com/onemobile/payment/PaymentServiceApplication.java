package com.onemobile.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Payment Service — owns the Payment aggregate, integrates with an external Payment Service
 * Provider (guarded by Resilience4j), and publishes payment replies via the Transactional Outbox.
 */
@SpringBootApplication
@EnableKafka
@EnableScheduling   // drives the Outbox relay poller
public class PaymentServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }
}
