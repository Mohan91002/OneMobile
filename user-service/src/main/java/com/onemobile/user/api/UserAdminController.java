package com.onemobile.user.api;

import com.onemobile.user.api.dto.ProfileResponse;
import com.onemobile.user.application.UserProfileService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative lookup API. Restricted to support/operations roles so they can read any user's
 * profile; a missing profile surfaces as HTTP 404 via {@code ProfileNotFoundException}.
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserAdminController {

    private final UserProfileService profiles;

    public UserAdminController(UserProfileService profiles) {
        this.profiles = profiles;
    }

    /** Read any user's profile by id. */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CSR','OPS')")
    public ProfileResponse get(@PathVariable String id) {
        return ProfileResponse.from(profiles.getById(id));
    }
}
