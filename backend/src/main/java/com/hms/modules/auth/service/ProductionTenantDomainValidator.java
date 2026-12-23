package com.hms.modules.auth.service;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"prod", "production"})
public class ProductionTenantDomainValidator {
    public ProductionTenantDomainValidator(@Value("${hms.tenant.base-domain}") String baseDomain) {
        String normalized = baseDomain.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("hms.com") || normalized.equals("localhost")
                || normalized.equals("127.0.0.1") || normalized.equals("example.com")
                || normalized.endsWith(".localhost") || normalized.endsWith(".example.com")
                || normalized.endsWith(".invalid")) {
            throw new IllegalStateException("Configure hms.tenant.base-domain with the real production tenant domain");
        }
    }
}
