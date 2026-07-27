package com.onemobile.user.application;

/**
 * Thrown when a requested user profile does not exist. Mapped to HTTP 404 by the
 * {@code GlobalExceptionHandler}.
 */
public class ProfileNotFoundException extends RuntimeException {

    public ProfileNotFoundException(String userId) {
        super("User profile not found: " + userId);
    }
}
