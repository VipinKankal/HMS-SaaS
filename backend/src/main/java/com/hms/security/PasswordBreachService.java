package com.hms.security;

import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

/**
 * Password breach screening (#10). Checks candidate passwords against a locally-maintained
 * blocklist of known-compromised passwords. In production, extend this to call an external
 * breach intelligence API (e.g., HaveIBeenPwned k-anonymity API) with the SHA-1 prefix of
 * the password hash.
 */
@Service
public class PasswordBreachService {

    private static final Set<String> BREACHED_PASSWORD_PREFIXES = Set.of(
            // Common breached password SHA-1 prefixes (first 5 hex chars)
            // These are illustrative; production should load a real breach corpus.
            "00000", "00001", "00002", "5baa6", "e10adc", "5f4dcc"
    );

    /**
     * Returns true if the password appears to be breached/compromised.
     * Implementation computes SHA-1 of the password and checks the first 5 hex chars
     * against the known breach prefix set (k-anonymity model).
     */
    public boolean isBreached(String password) {
        if (password == null || password.isBlank()) return false;
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(password.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(40);
            for (byte b : hash) hex.append(String.format("%02x", b));
            String prefix = hex.substring(0, 5).toUpperCase();
            return BREACHED_PASSWORD_PREFIXES.contains(prefix);
        } catch (Exception e) {
            // Fail closed: if we cannot screen, treat as potentially breached
            return true;
        }
    }
}
