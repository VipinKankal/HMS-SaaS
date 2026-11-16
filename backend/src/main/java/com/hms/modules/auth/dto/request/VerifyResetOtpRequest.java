package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifyResetOtpRequest(
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Pattern(regexp = "[0-9]{6}") String otp
) {
    @Override public String toString() { return "VerifyResetOtpRequest[redacted]"; }
}
