package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(
        @NotBlank @jakarta.validation.constraints.Size(max = 1024) String refreshToken
) {
    @Override public String toString() { return "RefreshRequest[redacted]"; }
}
