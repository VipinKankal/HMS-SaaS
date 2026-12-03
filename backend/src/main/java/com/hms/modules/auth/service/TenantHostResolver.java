package com.hms.modules.auth.service;

import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.hospitalurl.entity.HospitalUrl;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.hms.common.exception.UnauthorizedException;

/** Resolves only configured hospital subdomains; callers never trust a client organization id. */
@Service
public class TenantHostResolver {
    private static final Set<String> DEFAULT_RESERVED_LABELS = Set.of("admin", "api", "www");
    private static final String TENANT_SLUG_PATTERN = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?";

    private final OrganizationRepository organizations;
    private final HospitalUrlRepository hospitalUrls;
    private final String baseDomain;
    private final Set<String> reservedLabels;

    public TenantHostResolver(OrganizationRepository organizations, HospitalUrlRepository hospitalUrls,
            @Value("${hms.tenant.base-domain:vishukankal.com}") String baseDomain,
            @Value("${hms.tenant.reserved-labels:admin,api,www}") String reservedLabels) {
        this.organizations = organizations;
        this.hospitalUrls = hospitalUrls;
        this.baseDomain = normalizeBaseDomain(baseDomain);
        this.reservedLabels = parseReservedLabels(reservedLabels);
    }

    public HostResolution classify(String host) {
        String normalized = normalizeHost(host);
        if (normalized == null) return new HostResolution(HostType.UNKNOWN, null, null);
        if ("localhost".equals(normalized) || "127.0.0.1".equals(normalized)) {
            return new HostResolution(HostType.PLATFORM, normalized, null);
        }
        if (normalized.equals(baseDomain)) return new HostResolution(HostType.PLATFORM, normalized, null);

        String suffix = "." + baseDomain;
        if (!normalized.endsWith(suffix)) return new HostResolution(HostType.UNKNOWN, normalized, null);
        String label = normalized.substring(0, normalized.length() - suffix.length());
        if (label.contains(".") || !label.matches(TENANT_SLUG_PATTERN)) {
            return new HostResolution(HostType.UNKNOWN, normalized, null);
        }
        if (reservedLabels.contains(label)) return new HostResolution(HostType.RESERVED, normalized, null);

        UUID organizationId = activeOrganizationForSlug(label);
        return organizationId == null
                ? new HostResolution(HostType.UNKNOWN, normalized, null)
                : new HostResolution(HostType.TENANT, normalized, organizationId);
    }

    public UUID organizationFor(String host) {
        HostResolution resolution = classify(host);
        return resolution.type() == HostType.TENANT ? resolution.organizationId() : null;
    }

    private UUID activeOrganizationForSlug(String slug) {
        return hospitalUrls.findByUrlSlug(slug)
                .filter(url -> HospitalUrl.STATUS_ACTIVE.equals(url.getStatus())
                        || HospitalUrl.STATUS_RESERVED.equals(url.getStatus()))
                .flatMap(url -> organizations.findById(url.getOrganizationId()))
                .filter(o -> "ACTIVE".equals(o.getStatus()) && slug.equals(o.getSlug()))
                .map(o -> o.getId()).orElse(null);
    }

    /** True for a direct, single-label hospital host below the configured base domain. */
    public boolean isTenantHost(String host) {
        String normalized = normalizeHost(host);
        if (normalized == null) return false;
        String suffix = "." + baseDomain;
        if (!normalized.endsWith(suffix) || normalized.equals(baseDomain)) return false;
        String label = normalized.substring(0, normalized.length() - suffix.length());
        return !label.contains(".") && label.matches(TENANT_SLUG_PATTERN) && !reservedLabels.contains(label);
    }

    /** Resolves a hospital host or rejects an unknown tenant host before credentials are evaluated. */
    public UUID requireKnownOrganizationForLogin(String host) {
        HostResolution resolution = classify(host);
        if (resolution.type() == HostType.PLATFORM) return null;
        if (resolution.type() != HostType.TENANT) {
            throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "This hospital login URL is unavailable");
        }
        return resolution.organizationId();
    }

    /** Safe, public context used only to label the login screen; it exposes no identifiers. */
    public TenantHostContext loginContext(String host) {
        HostResolution resolution = classify(host);
        if (resolution.type() == HostType.PLATFORM) return new TenantHostContext(false, true, null, null);
        if (resolution.type() != HostType.TENANT) {
            String slug = candidateSlug(resolution.normalizedHost());
            return new TenantHostContext(slug != null, false, slug, null);
        }
        String slug = candidateSlug(resolution.normalizedHost());
        return organizations.findById(resolution.organizationId())
                .map(organization -> new TenantHostContext(true, true, slug, organization.getName()))
                .orElseGet(() -> new TenantHostContext(true, false, slug, null));
    }

    public enum HostType { PLATFORM, TENANT, RESERVED, UNKNOWN }

    public record HostResolution(HostType type, String normalizedHost, UUID organizationId) { }

    public record TenantHostContext(boolean tenantHost, boolean valid, String slug, String hospitalName) { }

    private static String normalizeBaseDomain(String domain) {
        String normalized = normalizeHost(domain);
        if (normalized == null || domain.indexOf(':') >= 0) {
            throw new IllegalArgumentException("Tenant base domain must be a valid DNS domain without a port");
        }
        return normalized;
    }

    private static Set<String> parseReservedLabels(String value) {
        if (value == null || value.isBlank()) return DEFAULT_RESERVED_LABELS;
        return java.util.Arrays.stream(value.split(","))
                .map(label -> label.trim().toLowerCase(Locale.ROOT))
                .filter(label -> label.matches(TENANT_SLUG_PATTERN))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private static String normalizeHost(String host) {
        if (host == null || host.isBlank() || host.indexOf(',') >= 0 || host.indexOf('/') >= 0
                || host.indexOf('@') >= 0 || host.indexOf('[') >= 0 || host.indexOf(']') >= 0) return null;
        String value = host.trim().toLowerCase(Locale.ROOT);
        int colon = value.lastIndexOf(':');
        if (colon >= 0) {
            String port = value.substring(colon + 1);
            if (!port.matches("[0-9]{1,5}")) return null;
            int portNumber;
            try { portNumber = Integer.parseInt(port); }
            catch (NumberFormatException ignored) { return null; }
            if (portNumber < 1 || portNumber > 65535) return null;
            value = value.substring(0, colon);
        }
        if (value.length() > 253 || value.endsWith(".") || value.startsWith(".") || value.contains("..")) return null;
        for (String label : value.split("\\.", -1)) {
            if (!label.matches(TENANT_SLUG_PATTERN)) return null;
        }
        return value;
    }

    private String candidateSlug(String normalizedHost) {
        if (normalizedHost == null) return null;
        String suffix = "." + baseDomain;
        if (!normalizedHost.endsWith(suffix)) return null;
        String label = normalizedHost.substring(0, normalizedHost.length() - suffix.length());
        return !label.contains(".") && label.matches(TENANT_SLUG_PATTERN) ? label : null;
    }
}
