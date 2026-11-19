package com.hms.modules.ipd.dto.response;

public record DependencyCheckResponse(
        String dependency,
        long count,
        boolean blocking,
        String message
) {
}
