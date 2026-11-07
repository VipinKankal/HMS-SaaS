package com.hms.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecurityConfigurationValidatorTest {

    @Test
    void rejectsUnsafeEnabledBootstrapCredentials() {
        assertThatThrownBy(() -> new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                true, "admin@example.test", "vishu@123"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("strong secret");
    }

    @Test
    void allowsDisabledBootstrapWithoutMfa() {
        new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                false, "", "");
    }
}
