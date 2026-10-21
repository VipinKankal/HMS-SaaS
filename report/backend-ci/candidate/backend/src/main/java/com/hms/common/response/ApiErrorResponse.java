package com.hms.common.response;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        boolean success,
        ApiError error,
        Instant timestamp,
        String requestId
) {
    public static ApiErrorResponse failure(String code, String message, String requestId) {
        return failure(code, message, List.of(), requestId);
    }

    public static ApiErrorResponse failure(String code, String message, List<String> details, String requestId) {
        return new ApiErrorResponse(false, new ApiError(code, message, details), Instant.now(), requestId);
    }
}
