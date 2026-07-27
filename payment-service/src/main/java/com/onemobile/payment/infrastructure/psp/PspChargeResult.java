package com.onemobile.payment.infrastructure.psp;

/**
 * Outcome of a synchronous charge attempt against the Payment Service Provider.
 *
 * <ul>
 *   <li>{@code approved == true}  → {@code pspReference} carries the PSP's capture reference,
 *       {@code declineReason} is null.</li>
 *   <li>{@code approved == false} → a <em>business</em> decline; {@code declineReason} explains why
 *       and {@code pspReference} is null. This is a terminal outcome, not an error.</li>
 * </ul>
 *
 * <p>A transient PSP outage is NOT represented here — it surfaces as a {@link PspUnavailableException}.
 */
public record PspChargeResult(boolean approved, String pspReference, String declineReason) {

    public static PspChargeResult approved(String pspReference) {
        return new PspChargeResult(true, pspReference, null);
    }

    public static PspChargeResult declined(String declineReason) {
        return new PspChargeResult(false, null, declineReason);
    }
}
