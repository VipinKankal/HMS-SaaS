package com.hms.modules.auth.service;

import java.net.URI;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Builds every public hospital URL from the environment's canonical templates. */
@Service
public class TenantUrlBuilder {
    private static final String SLUG = "{slug}";
    private static final String TOKEN = "__TOKEN__";
    private final String loginTemplate;
    private final String invitationTemplate;
    private final String baseDomain;

    public TenantUrlBuilder(
            @Value("${hms.tenant.login-url-template:http://{slug}.localhost:5173/login}") String loginTemplate,
            @Value("${hms.invitation.accept-url-template:http://{slug}.localhost:5173/accept-invitation?token=__TOKEN__}") String invitationTemplate,
            @Value("${hms.tenant.base-domain:localhost}") String baseDomain) {
        this.baseDomain = baseDomain.toLowerCase(Locale.ROOT).trim();
        requireTemplate(loginTemplate, SLUG, "Tenant login URL template");
        requireTemplate(invitationTemplate, SLUG, "Invitation URL template");
        requireTemplate(invitationTemplate, TOKEN, "Invitation URL template");
        validate(loginTemplate.replace(SLUG, "tenant"));
        validate(invitationTemplate.replace(SLUG, "tenant").replace(TOKEN, "token"));
        this.loginTemplate = loginTemplate;
        this.invitationTemplate = invitationTemplate;
        validateInvitationUrl(invitationTemplate.replace(SLUG, "tenant").replace(TOKEN, "token"));
    }

    public String loginUrl(String slug) {
        return loginTemplate.replace(SLUG, validSlug(slug));
    }

    public String invitationUrl(String slug, String rawToken, String roleCode) {
        String type = "HOSPITAL_OWNER".equals(roleCode) ? "owner" : "admin";
        if (rawToken == null || rawToken.isBlank()) throw new IllegalArgumentException("Invitation token is required");
        String url = invitationTemplate.replace(SLUG, validSlug(slug)).replace(TOKEN,
                java.net.URLEncoder.encode(rawToken, java.nio.charset.StandardCharsets.UTF_8));
        url = url + (url.contains("?") ? "&" : "?") + "type=" + type;
        validateInvitationUrl(url);
        return url;
    }

    public void validateInvitationUrl(String url) {
        validate(url);
        URI actual = URI.create(url);
        URI canonical = URI.create(invitationTemplate.replace(SLUG, "tenant").replace(TOKEN, "token"));
        String host = actual.getHost().toLowerCase(Locale.ROOT);
        String suffix = "." + baseDomain;
        if (!host.endsWith(suffix)) throw new IllegalArgumentException("Invitation URL must use the canonical tenant authority");
        validSlug(host.substring(0, host.length() - suffix.length()));
        if (!actual.getScheme().equalsIgnoreCase(canonical.getScheme()) || actual.getPort() != canonical.getPort())
            throw new IllegalArgumentException("Invitation URL must use the configured scheme and port");
    }

    private static String validSlug(String slug) {
        if (slug == null || !slug.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) {
            throw new IllegalArgumentException("A valid tenant slug is required");
        }
        return slug;
    }

    private static void requireTemplate(String template, String token, String name) {
        if (template == null || !template.contains(token)) throw new IllegalArgumentException(name + " must contain " + token);
    }

    private static void validate(String template) {
        URI uri = URI.create(template);
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Tenant URL templates must be absolute HTTP(S) URLs");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.startsWith("admin.") || host.startsWith("api.") || host.startsWith("www.")) {
            throw new IllegalArgumentException("Reserved tenant host label is not allowed");
        }
    }
}
