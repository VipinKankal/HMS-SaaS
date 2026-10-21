package com.hms.modules.auth.dto.response;

/**
 * One-time display of a newly generated TOTP secret and its provisioning URI (spec 74).
 * The secret is shown only during setup; only its encrypted form is persisted.
 */
public record MfaSetupResponse(String secret, String otpauthUri) {
    @Override public String toString() { return "MfaSetupResponse[redacted]"; }
}