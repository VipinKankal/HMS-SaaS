package com.hms.modules.user.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.request.ResetPasswordRequest;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.user.entity.PasswordResetToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.PasswordResetTokenRepository;
import com.hms.modules.user.repository.UserRepository;
/**
 * Self-service password reset (spec 38). A one-time token is issued only for a uniquely
 * identifiable active account; unknown, ambiguous or inactive accounts receive an identical
 * response so the endpoint cannot be used for account enumeration. The raw token is never
 * persisted — only its SHA-256 digest — and is delivered to the account owner through the
 * notification pipeline. Successful reset rotates the credential, bumps the token version
 * (invalidating live JWTs and refresh tokens) and records an audit event.
 */
@Service
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String TEMPLATE_CODE = "PASSWORD_RESET";
    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String TOKEN_PLACEHOLDER = "__TOKEN__";

    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAuditService loginAuditService;
    private final NotificationEventPublisher notificationPublisher;
    private final Duration tokenLifetime;
    private final String resetUrlTemplate;

    public PasswordResetService(PasswordResetTokenRepository tokens,
                                UserRepository users,
                                UserService userService,
                                RefreshTokenService refreshTokenService,
                                LoginAuditService loginAuditService,
                                NotificationEventPublisher notificationPublisher,
                                @Value("${hms.security.password-reset-token-ttl-minutes:30}") long tokenTtlMinutes,
                                @Value("${hms.security.password-reset-url-template:"
                                        + "https://app.hms-saas.local/reset-password?token=__TOKEN__}") String resetUrlTemplate) {
        if (tokenTtlMinutes < 5 || tokenTtlMinutes > 1440) {
            throw new IllegalArgumentException("Password-reset token TTL must be 5 to 1440 minutes");
        }
        if (resetUrlTemplate == null || !resetUrlTemplate.contains(TOKEN_PLACEHOLDER)) {
            throw new IllegalArgumentException("Password-reset URL template must contain " + TOKEN_PLACEHOLDER);
        }
        this.tokens = tokens;
        this.users = users;
        this.userService = userService;
        this.refreshTokenService = refreshTokenService;
        this.loginAuditService = loginAuditService;
        this.notificationPublisher = notificationPublisher;
        this.tokenLifetime = Duration.ofMinutes(tokenTtlMinutes);
        this.resetUrlTemplate = resetUrlTemplate;
    }

    @Transactional
    public void requestReset(UUID organizationId, String email) {
        String normalizedEmail = UserService.normalizeEmail(email);
        List<User> matches;
        if (organizationId != null) {
            matches = users.findTop2ByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId);
        } else {
            matches = users.findTop2ByEmailIgnoreCase(normalizedEmail);
        }
        if (matches.size() != 1) {
            loginAuditService.record(null, null, normalizedEmail, "PASSWORD_RESET_REQUEST", false, "ACCOUNT_NOT_FOUND");
            return;
        }
        User user = matches.get(0);
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            loginAuditService.record(user.getId(), user.getOrganizationId(), normalizedEmail, "PASSWORD_RESET_REQUEST", false,
                    "ACCOUNT_" + user.getStatus());
            return;
        }
        String raw = generateRawToken();
        Instant now = Instant.now();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUserId(user.getId());
        resetToken.setTokenHash(hash(raw));
        resetToken.setExpiresAt(now.plus(tokenLifetime));
        resetToken.setCreatedAt(now);
        tokens.save(resetToken);
        String resetUrl = resetUrlTemplate.replace(TOKEN_PLACEHOLDER, raw);
        notificationPublisher.publish(new NotificationEvent(
                user.getOrganizationId(), null, user.getId(), null,
                "PASSWORD_RESET_REQUEST", CHANNEL_EMAIL, user.getEmail(), TEMPLATE_CODE,
                Map.of("firstName", user.getFirstName(), "resetUrl", resetUrl,
                        "expiresInMinutes", (int) tokenLifetime.toMinutes()),
                null, null, now));
        loginAuditService.record(user.getId(), user.getOrganizationId(), normalizedEmail, "PASSWORD_RESET_REQUEST", true, null);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String raw = request.token();
        if (raw == null || raw.isBlank() || raw.length() > 1024) throw invalidToken();
        PasswordResetToken resetToken = tokens.findByTokenHashForUpdate(hash(raw))
                .orElseThrow(PasswordResetService::invalidToken);
        if (resetToken.getConsumedAt() != null || resetToken.getExpiresAt() == null
                || !resetToken.getExpiresAt().isAfter(Instant.now())) throw invalidToken();
        User user = users.findById(resetToken.getUserId()).orElseThrow(PasswordResetService::invalidToken);
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }
        userService.setPassword(user.getId(), request.newPassword(), false);
        refreshTokenService.revokeAll(user.getId());
        resetToken.setConsumedAt(Instant.now());
        tokens.save(resetToken);
        loginAuditService.record(user.getId(), user.getOrganizationId(), user.getEmail(),
                "PASSWORD_RESET", true, null);
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static BusinessValidationException invalidToken() {
        return new BusinessValidationException("PASSWORD_RESET_TOKEN_INVALID",
                "Password reset token is invalid or has expired");
    }
}