package com.hms.modules.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank @Size(min = 8, max = 200) String newPassword,
        Boolean mustChangePassword
) {
    @Override public String toString() { return "ResetPasswordRequest[redacted]"; }
}
