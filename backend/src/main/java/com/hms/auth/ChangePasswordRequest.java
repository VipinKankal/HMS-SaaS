package com.hms.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank @Size(max = 200) String currentPassword,
        @NotBlank @Size(min = 8, max = 200) String newPassword
) {
    @Override public String toString() { return "ChangePasswordRequest[redacted]"; }
}
