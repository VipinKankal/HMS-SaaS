package com.hms.modules.auth.dto.request;

public record LogoutRequest(
        @jakarta.validation.constraints.Size(max = 1024) String refreshToken
) {
    @Override public String toString() { return "LogoutRequest[redacted]"; }
}
