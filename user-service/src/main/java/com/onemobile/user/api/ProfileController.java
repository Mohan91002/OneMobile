package com.onemobile.user.api;

import com.onemobile.user.api.dto.AddressRequest;
import com.onemobile.user.api.dto.ProfileResponse;
import com.onemobile.user.api.dto.UpdateProfileRequest;
import com.onemobile.user.application.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Self-service profile API. Every endpoint operates on the caller's own profile, resolved from
 * the validated JWT ({@code sub}); a profile is provisioned lazily on first read.
 */
@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {

    private final UserProfileService profiles;

    public ProfileController(UserProfileService profiles) {
        this.profiles = profiles;
    }

    /** Return (creating on first access) the caller's own profile. */
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return ProfileResponse.from(profiles.getOrCreateFromJwt(jwt));
    }

    /** Update the caller's display name. */
    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ProfileResponse update(@Valid @RequestBody UpdateProfileRequest req,
                                  @AuthenticationPrincipal Jwt jwt) {
        return ProfileResponse.from(profiles.updateProfile(jwt.getSubject(), req.fullName()));
    }

    /** Add an address to the caller's profile. */
    @PostMapping("/me/addresses")
    @PreAuthorize("isAuthenticated()")
    public ProfileResponse addAddress(@Valid @RequestBody AddressRequest req,
                                      @AuthenticationPrincipal Jwt jwt) {
        return ProfileResponse.from(profiles.addAddress(jwt.getSubject(), req.toAddress()));
    }
}
