package com.onemobile.payment.api;

import com.onemobile.payment.api.dto.PaymentResponse;
import com.onemobile.payment.domain.Payment;
import com.onemobile.payment.infrastructure.persistence.PaymentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Payment query + refund API. AuthN is enforced at the gateway and re-validated here (resource
 * server); AuthZ is method-level (RBAC + ABAC "own data" checks). Charges are NOT initiated over
 * HTTP — they are driven asynchronously by the {@code ProcessPayment} command off Kafka.
 */
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentRepository payments;

    public PaymentController(PaymentRepository payments) {
        this.payments = payments;
    }

    /** Read one payment. Customers may read only their own; CSR/OPS may read any. */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER','CSR','OPS')")
    public PaymentResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        Payment payment = payments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        enforceOwnData(payment, jwt);
        return PaymentResponse.from(payment);
    }

    /** Look up the (single) payment for an order. Same own-data rule as {@link #get}. */
    @GetMapping(params = "orderId")
    @PreAuthorize("hasAnyRole('CUSTOMER','CSR','OPS')")
    public PaymentResponse getByOrder(@RequestParam UUID orderId, @AuthenticationPrincipal Jwt jwt) {
        Payment payment = payments.findByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        enforceOwnData(payment, jwt);
        return PaymentResponse.from(payment);
    }

    /**
     * Initiate a refund for a captured payment. Guarded by the {@code payment:refund} OAuth2 scope
     * (privileged operation). Returns 202 Accepted; the refund would be processed asynchronously.
     */
    @PostMapping("/{id}/refund")
    @PreAuthorize("hasAuthority('SCOPE_payment:refund')")
    public ResponseEntity<Void> refund(@PathVariable UUID id) {
        // STUB: no real refund logic yet. A full implementation would issue a reverse charge to
        // the PSP, transition the payment to REFUNDED, and emit a PaymentRefunded event via the
        // Outbox. Left as a placeholder for a future story.
        return ResponseEntity.accepted().build();
    }

    // --- ABAC "own data" helpers (mirror OrderController) ---

    private static void enforceOwnData(Payment payment, Jwt jwt) {
        if (isPlainCustomer(jwt) && !payment.getCustomerId().equals(subject(jwt))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your payment");
        }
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
