package com.hms.common.security;

import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.hms.common.exception.BusinessValidationException;

/**
 * Central password policy applied whenever a raw password is set or changed.
 * Configurable via {@code hms.security.password-policy.*} properties.
 */
@Component
public class PasswordPolicy {

    public static final String VIOLATION_CODE = "PASSWORD_POLICY_VIOLATION";

    private static final Pattern UPPERCASE = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    private final int minLength;
    private final boolean requireUppercase;
    private final boolean requireLowercase;
    private final boolean requireDigit;

    public PasswordPolicy(@Value("${hms.security.password-policy.min-length:8}") int minLength,
                          @Value("${hms.security.password-policy.require-uppercase:true}") boolean requireUppercase,
                          @Value("${hms.security.password-policy.require-lowercase:true}") boolean requireLowercase,
                          @Value("${hms.security.password-policy.require-digit:true}") boolean requireDigit) {
        this.minLength = minLength;
        this.requireUppercase = requireUppercase;
        this.requireLowercase = requireLowercase;
        this.requireDigit = requireDigit;
    }

    public void validate(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < minLength) {
            throw new BusinessValidationException(VIOLATION_CODE,
                    "Password must be at least " + minLength + " characters long");
        }
        if (requireUppercase && !UPPERCASE.matcher(rawPassword).find()) {
            throw new BusinessValidationException(VIOLATION_CODE,
                    "Password must contain at least one uppercase letter");
        }
        if (requireLowercase && !LOWERCASE.matcher(rawPassword).find()) {
            throw new BusinessValidationException(VIOLATION_CODE,
                    "Password must contain at least one lowercase letter");
        }
        if (requireDigit && !DIGIT.matcher(rawPassword).find()) {
            throw new BusinessValidationException(VIOLATION_CODE,
                    "Password must contain at least one digit");
        }
    }
}
