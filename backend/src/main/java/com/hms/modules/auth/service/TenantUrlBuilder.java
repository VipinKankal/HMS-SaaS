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
            @Value("${hms.tenant.login-url-template}") String loginTemplate,
            @Value("${hms.invitation.accept-url-template}") String invitationTemplate,
            @Value("${hms.tenant.base-domain}") String baseDomain) {
        this.baseDomain = baseDomain.toLowerCase(Locale.ROOT).trim();
        requireTemplate(loginTemplate, SLUG, "Tenant login URL template");
        requireTemplate(invitationTemplate, SLUG, "Invitation URL template");
        requireTemplate(invitationTemplate, TOKEN, "Invitation URL template");
        URI login = validate(loginTemplate.replace(SLUG, "tenant"));
        URI invitation = validate(invitationTemplate.replace(SLUG, "tenant").replace(TOKEN, "token"));
        validateTenantAuthority(login);
        validateTenantAuthority(invitation);
        if (!login.getScheme().equalsIgnoreCase(invitation.getScheme())
                || login.getPort() != invitation.getPort()) {
            throw new IllegalArgumentException("Tenant login and invitation URLs must use the same scheme and port");
        }
        this.loginTemplate = loginTemplate;
        this.invitationTemplate = invitationTemplate;
        validateInvitationUrl(invitation.toString());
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

    public String emailChangeVerificationUrl(String slug, String rawToken) {
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{32,128}")) {
            throw new IllegalArgumentException("Email-change token is invalid");
        }
        return tenantUrl(slug, "/verify-email-change", "token=" + rawToken);
    }

    public String passwordResetUrl(String rawToken) {
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{32,128}")) {
            throw new IllegalArgumentException("Password-reset token is invalid");
        }
        return tenantUrl(null, "/reset-password", "token=" + rawToken);
    }

    public String forgotPasswordUrl(String slug) {
        return tenantUrl(slug, "/forgot-password", "otp=1");
    }

    private String tenantUrl(String slug, String path, String query) {
        URI canonical = URI.create(invitationTemplate.replace(SLUG, "tenant").replace(TOKEN, "token"));
        String host = slug == null ? baseDomain : validSlug(slug) + "." + baseDomain;
        try {
            return new URI(canonical.getScheme(), null, host, canonical.getPort(),
                    path, query, null).toASCIIString();
        } catch (java.net.URISyntaxException exception) {
            throw new IllegalArgumentException("Tenant URL could not be built", exception);
        }
    }

    public void validateInvitationUrl(String url) {
        URI actual = validate(url);
        validateTenantAuthority(actual);
        URI canonical = URI.create(invitationTemplate.replace(SLUG, "tenant").replace(TOKEN, "token"));
        if (!actual.getScheme().equalsIgnoreCase(canonical.getScheme()) || actual.getPort() != canonical.getPort())
            throw new IllegalArgumentException("Invitation URL must use the configured scheme and port");
    }

    private void validateTenantAuthority(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        String suffix = "." + baseDomain;
        if (!host.endsWith(suffix)) {
            throw new IllegalArgumentException("Tenant URL must use the canonical tenant authority");
        }
        validSlug(host.substring(0, host.length() - suffix.length()));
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

    private static URI validate(String template) {
        URI uri = URI.create(template);
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Tenant URL templates must be absolute HTTP(S) URLs");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.startsWith("admin.") || host.startsWith("api.") || host.startsWith("www.")) {
            throw new IllegalArgumentException("Reserved tenant host label is not allowed");
        }
        return uri;
    }
}
