package com.hms.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;

/** Fails production startup when security-critical configuration is missing or unsafe. */
@Component
@Profile("prod | production")
public class ProductionSecurityConfigurationValidator {
    public ProductionSecurityConfigurationValidator(
            @Value("${hms.security.jwt.private-key-location:}") String jwtKey,
            @Value("${hms.security.cors.allowed-origins:}") String corsOrigins,
            @Value("${DB_URL:}") String databaseUrl,
            @Value("${DB_USERNAME:}") String databaseUser,
            @Value("${DB_PASSWORD:}") String databasePassword,
            @Value("${hms.bootstrap.super-admin.enabled:false}") boolean bootstrapEnabled,
            @Value("${hms.bootstrap.super-admin.email:}") String bootstrapEmail,
            @Value("${hms.bootstrap.super-admin.password:}") String bootstrapPassword,
            @Value("${hms.security.auth-cookie-secure:false}") boolean authCookieSecure) {
        require("HMS_JWT_PRIVATE_KEY_LOCATION", jwtKey);
        if (!authCookieSecure) {
            throw new IllegalStateException(
                    "HMS_SECURITY_AUTH_COOKIE_SECURE must be true for the production profile.");
        }
        require("DB_URL", databaseUrl);
        require("DB_USERNAME", databaseUser);
        require("DB_PASSWORD", databasePassword);
        if (bootstrapEnabled) {
            requireBootstrap("HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL", bootstrapEmail);
            requireBootstrapPassword(bootstrapPassword);
        }
        if (corsOrigins.isBlank()) throw new IllegalStateException("Production CORS whitelist is required.");
        Arrays.stream(corsOrigins.split(","))
            .map(value -> value.trim())
                .filter(value -> !value.isEmpty())
                .forEach(ProductionSecurityConfigurationValidator::validateOrigin);
    }

    private static void require(String name, String value) {
        if (value == null || value.isBlank() || value.contains("example.com")) {
            throw new IllegalStateException(name + " is required for the production profile.");
        }
    }

    private static void requireBootstrap(String name, String value) {
        if (value == null || value.isBlank() || value.contains("example.com")) {
            throw new IllegalStateException(name + " is required when privileged bootstrap is enabled.");
        }
    }

    private static void requireBootstrapPassword(String value) {
        if (value == null || value.length() < 12 || value.isBlank()
                || value.equalsIgnoreCase("password") || value.equalsIgnoreCase("vishu@123")) {
            throw new IllegalStateException("HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD must be an explicit strong secret.");
        }
    }

    private static void validateOrigin(String origin) {
        URI uri = URI.create(origin);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getPath() != null && !uri.getPath().isEmpty()
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalStateException("Production CORS origins must be exact HTTPS origins.");
        }
    }
}
