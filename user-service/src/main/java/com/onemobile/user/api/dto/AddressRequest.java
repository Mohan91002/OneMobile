package com.onemobile.user.api.dto;

import com.onemobile.user.domain.Address;
import jakarta.validation.constraints.NotBlank;

/** Inbound payload for adding an address to the caller's profile. */
public record AddressRequest(
        String label,
        @NotBlank String line1,
        String line2,
        @NotBlank String city,
        String state,
        String postalCode,
        @NotBlank String country
) {
    /** Map this request onto the embedded domain {@link Address}. */
    public Address toAddress() {
        return new Address(label, line1, line2, city, state, postalCode, country);
    }
}
