package com.onemobile.user.api.dto;

import com.onemobile.user.domain.Address;
import com.onemobile.user.domain.UserProfile;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Outbound user-profile representation. */
public record ProfileResponse(
        String id,
        String username,
        String email,
        String fullName,
        List<AddressView> addresses,
        Set<String> roles,
        Instant createdAt,
        Instant updatedAt
) {
    public record AddressView(String label, String line1, String line2, String city,
                              String state, String postalCode, String country) {
        static AddressView from(Address a) {
            return new AddressView(a.getLabel(), a.getLine1(), a.getLine2(), a.getCity(),
                    a.getState(), a.getPostalCode(), a.getCountry());
        }
    }

    public static ProfileResponse from(UserProfile p) {
        List<AddressView> addresses = p.getAddresses().stream()
                .map(AddressView::from)
                .toList();
        return new ProfileResponse(p.getId(), p.getUsername(), p.getEmail(), p.getFullName(),
                addresses, p.getRoles(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
