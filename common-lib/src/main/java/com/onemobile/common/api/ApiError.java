package com.onemobile.common.api;

import java.time.Instant;
import java.util.List;

/**
 * RFC-7807-flavoured error body returned by every service for a consistent client contract.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String traceId,
        List<String> details
) {
    public static ApiError of(int status, String error, String message, String path, String traceId) {
        return new ApiError(Instant.now(), status, error, message, path, traceId, List.of());
    }
}
