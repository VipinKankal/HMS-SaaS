package com.hms.modules.auth.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionTenantDomainValidatorTest {
    @Test
    void acceptsAConfiguredProductionDomain() {
        assertThatCode(() -> new ProductionTenantDomainValidator("tenant.hospital.example.org"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsKnownPlaceholderDomains() {
        for (String domain : new String[] {
                "hms.com", "localhost", "127.0.0.1", "hms.example.com", "example.com", "test.invalid" }) {
            assertThatThrownBy(() -> new ProductionTenantDomainValidator(domain))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
