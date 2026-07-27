package com.onemobile.user.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Inbound payload for updating the caller's display name. */
public record UpdateProfileRequest(
        @NotBlank String fullName
) {
}
