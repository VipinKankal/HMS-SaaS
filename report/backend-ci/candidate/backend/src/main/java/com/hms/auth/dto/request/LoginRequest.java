package com.hms.modules.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 200) String password,
        java.util.UUID organizationId,
        @Size(max = 10) String mfaCode
) {
    public LoginRequest(String email, String password) { this(email, password, null, null); }
    public LoginRequest(String email, String password, java.util.UUID organizationId) {
        this(email, password, organizationId, null);
    }
    @Override public String toString() { return "LoginRequest[redacted]"; }
}
