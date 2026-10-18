package com.hms.auth.service;

import com.hms.organization.repository.OrganizationRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Resolves only configured hospital subdomains; callers never trust a client organization id. */
@Service
public class TenantHostResolver {
    private final OrganizationRepository organizations;
    private final String baseDomain;
    public TenantHostResolver(OrganizationRepository organizations,
            @Value("${hms.tenant.base-domain:vishukankal.com}") String baseDomain) {
        this.organizations = organizations; this.baseDomain = baseDomain.toLowerCase(Locale.ROOT);
    }
    public UUID organizationFor(String host) {
        if (host == null || host.isBlank()) return null;
        String value = host.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
        String suffix = "." + baseDomain;
        if (!value.endsWith(suffix) || value.equals(baseDomain)) return null;
        String slug = value.substring(0, value.length() - suffix.length());
        if (slug.contains(".")) return null;
        return organizations.findBySlugAndStatus(slug, "ACTIVE").map(o -> o.getId()).orElse(null);
    }
}
