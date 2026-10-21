package com.hms.modules.auth.service;

import com.hms.modules.organization.repository.OrganizationRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.hms.common.exception.UnauthorizedException;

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

    /** True for a direct, single-label hospital host below the configured base domain. */
    public boolean isTenantHost(String host) {
        String value = normalizedHost(host);
        String suffix = "." + baseDomain;
        return value.endsWith(suffix) && !value.equals(baseDomain)
                && !value.substring(0, value.length() - suffix.length()).contains(".")
                && !"admin".equals(value.substring(0, value.length() - suffix.length()));
    }

    /** Resolves a hospital host or rejects an unknown tenant host before credentials are evaluated. */
    public UUID requireKnownOrganizationForLogin(String host) {
        if (!isTenantHost(host)) return null;
        UUID organizationId = organizationFor(host);
        if (organizationId == null) {
            throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "This hospital login URL is unavailable");
        }
        return organizationId;
    }

    /** Safe, public context used only to label the login screen; it exposes no identifiers. */
    public TenantHostContext loginContext(String host) {
        if (!isTenantHost(host)) return new TenantHostContext(false, true, null, null);
        String value = normalizedHost(host);
        String slug = value.substring(0, value.length() - baseDomain.length() - 1);
        return organizations.findBySlugAndStatus(slug, "ACTIVE")
                .map(organization -> new TenantHostContext(true, true, slug, organization.getName()))
                .orElseGet(() -> new TenantHostContext(true, false, slug, null));
    }

    public record TenantHostContext(boolean tenantHost, boolean valid, String slug, String hospitalName) { }

    private static String normalizedHost(String host) {
        return host == null ? "" : host.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
    }
}
