package com.onemobile.gateway.web;

import com.onemobile.common.api.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Circuit-breaker fallbacks. When a downstream route's breaker is open, the gateway forwards
 * here instead of hanging, returning a fast, well-formed 503 the client can handle gracefully.
 *
 * <p>The gateway's {@code forward:} preserves the original HTTP method, so these mappings accept
 * ANY method (not just GET) — a failed {@code POST /orders} must also land here.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/orders")
    public Mono<ResponseEntity<ApiError>> orders() {
        return degraded("Order service is temporarily unavailable. Please retry shortly.");
    }

    @RequestMapping("/payments")
    public Mono<ResponseEntity<ApiError>> payments() {
        return degraded("Payment service is temporarily unavailable. Your order is safe.");
    }

    @RequestMapping("/users")
    public Mono<ResponseEntity<ApiError>> users() {
        return degraded("User service is temporarily unavailable.");
    }

    private Mono<ResponseEntity<ApiError>> degraded(String message) {
        ApiError body = ApiError.of(HttpStatus.SERVICE_UNAVAILABLE.value(),
                "Service Unavailable", message, "/fallback", null);
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body));
    }
}
