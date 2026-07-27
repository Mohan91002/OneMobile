package com.onemobile.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Order Service — owns the Order aggregate, the Saga orchestrator that drives order placement,
 * and the Transactional Outbox relay.
 */
@SpringBootApplication
@EnableKafka
@EnableScheduling   // drives the Outbox relay poller
public class OrderServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
