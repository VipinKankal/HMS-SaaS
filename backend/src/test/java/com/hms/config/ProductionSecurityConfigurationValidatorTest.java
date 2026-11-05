package com.hms.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecurityConfigurationValidatorTest {

    @Test
    void rejectsProductionWhenMfaIsDisabled() {
        assertThatThrownBy(() -> new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                false, "", "", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MFA is mandatory");
    }

    @Test
    void rejectsUnsafeEnabledBootstrapCredentials() {
        assertThatThrownBy(() -> new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                true, "admin@example.test", "vishu@123", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("strong secret");
    }

    @Test
    void allowsDisabledBootstrapWithMandatoryMfa() {
        new ProductionSecurityConfigurationValidator(
                "file:/keys/jwt.pem", "https://admin.example.test", "jdbc", "user", "secret",
                false, "", "", true);
    }
}
