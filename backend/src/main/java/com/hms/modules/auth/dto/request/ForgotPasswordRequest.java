package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ForgotPasswordRequest(
        @NotBlank @Size(max = 200) String email,
        UUID organizationId
) {
    @Override public String toString() { return "ForgotPasswordRequest[redacted]"; }
}