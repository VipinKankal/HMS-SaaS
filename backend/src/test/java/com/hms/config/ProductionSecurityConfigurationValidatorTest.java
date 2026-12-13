package com.hms.config;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecurityConfigurationValidatorTest {

    @Test
    void rejectsUnsafeEnabledBootstrapCredentials() {
        assertThatThrownBy(() -> new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                true, "admin@example.test", "vishu@123", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("strong secret");
    }

    @Test
    void rejectsProductionWhenAuthCookiesAreNotSecure() {
        assertThatThrownBy(() -> new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                false, "", "", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HMS_SECURITY_AUTH_COOKIE_SECURE must be true");
    }

    @Test
    void allowsDisabledBootstrapWithoutMfa() {
        new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                false, "", "", true);
    }

    @Test
    void activatesForBothProductionProfileNames() {
        for (String profile : List.of("prod", "production")) {
            try (var context = new AnnotationConfigApplicationContext()) {
                context.getEnvironment().setActiveProfiles(profile);
                context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                        "hms.security.jwt.private-key-location", "file:/keys/jwt.pem",
                        "hms.security.cors.allowed-origins", "https://admin.example.test",
                        "DB_URL", "jdbc:postgresql://localhost/hms_test",
                        "DB_USERNAME", "user",
                        "DB_PASSWORD", "secret",
                        "hms.security.auth-cookie-secure", "true")));
                context.register(ProductionSecurityConfigurationValidator.class);
                context.refresh();
                assertThat(context.getBean(ProductionSecurityConfigurationValidator.class)).isNotNull();
            }
        }
    }
}
