package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailChangeVerificationRequest(
        @NotBlank @Size(max = 256) String token
) {
    @Override public String toString() { return "EmailChangeVerificationRequest[redacted]"; }
}
