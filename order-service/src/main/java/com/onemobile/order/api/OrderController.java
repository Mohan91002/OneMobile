package com.onemobile.order.api;

import com.onemobile.order.api.dto.OrderResponse;
import com.onemobile.order.api.dto.PlaceOrderRequest;
import com.onemobile.order.application.PlaceOrderCommand;
import com.onemobile.order.application.saga.OrderSagaOrchestrator;
import com.onemobile.order.domain.Order;
import com.onemobile.order.infrastructure.persistence.OrderRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Order intake API. AuthN is enforced at the gateway and re-validated here (resource server);
 * AuthZ is method-level (RBAC + ABAC "own data" checks).
 */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderSagaOrchestrator saga;
    private final OrderRepository orders;

    public OrderController(OrderSagaOrchestrator saga, OrderRepository orders) {
        this.saga = saga;
        this.orders = orders;
    }

    /**
     * Place an order. Returns 202 Accepted: the order is persisted and the payment saga runs
     * asynchronously, so the client polls / receives a webhook for the final status.
     */
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<OrderResponse> place(@Valid @RequestBody PlaceOrderRequest req,
                                               @AuthenticationPrincipal Jwt jwt) {
        UUID customerId = subject(jwt);
        var lines = req.items().stream()
                .map(i -> new PlaceOrderCommand.Line(i.sku(), i.brand(), i.quantity(), i.unitPrice()))
                .toList();
        Order order = saga.placeOrder(
                new PlaceOrderCommand(customerId, req.currencyOrDefault(), req.paymentMethodToken(), lines));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(OrderResponse.from(order));
    }

    /** Read one order. Customers may read only their own; CSR/OPS may read any. */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER','CSR','OPS')")
    public OrderResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        Order order = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (isPlainCustomer(jwt) && !order.getCustomerId().equals(subject(jwt))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your order");
        }
        return OrderResponse.from(order);
    }

    /** List the caller's own orders. */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<OrderResponse> myOrders(@AuthenticationPrincipal Jwt jwt) {
        return orders.findByCustomerIdOrderByCreatedAtDesc(subject(jwt)).stream()
                .map(OrderResponse::from)
                .toList();
    }

    private static UUID subject(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static boolean isPlainCustomer(Jwt jwt) {
        var roles = rolesOf(jwt);
        return roles.contains("CUSTOMER") && !roles.contains("CSR") && !roles.contains("OPS");
    }

    @SuppressWarnings("unchecked")
    private static List<String> rolesOf(Jwt jwt) {
        Object realm = jwt.getClaims().get("realm_access");
        if (realm instanceof java.util.Map<?, ?> m && m.get("roles") instanceof List<?> r) {
            return r.stream().map(Object::toString).toList();
        }
        return List.of();
    }
}
