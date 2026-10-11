package com.hms.common.response;

import java.time.Instant;

public record ApiResponse<T>(
        boolean success,
        T data,
        String message,
        Instant timestamp,
        String requestId
) {
    public static <T> ApiResponse<T> success(T data, String message, String requestId) {
        return new ApiResponse<>(true, data, message, Instant.now(), requestId);
    }
}
