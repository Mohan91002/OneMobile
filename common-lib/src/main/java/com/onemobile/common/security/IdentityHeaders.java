package com.onemobile.common.security;

/**
 * Trusted identity headers injected by the API Gateway after it validates the JWT. Downstream
 * services use them for logging/convenience; <strong>authorization decisions still rely on the
 * re-validated JWT</strong> (defence in depth), never on these headers alone.
 */
public final class IdentityHeaders {

    private IdentityHeaders() {}

    public static final String USER_ID   = "X-User-Id";
    public static final String USERNAME  = "X-Username";
    public static final String ROLES     = "X-User-Roles";   // comma-separated
    public static final String TENANT_ID = "X-Tenant-Id";
    public static final String CORRELATION_ID = "X-Correlation-Id";
}
