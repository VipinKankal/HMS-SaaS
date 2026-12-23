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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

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
import com.hms.modules.user.repository.UserCredentialRepository;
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
    private static final BCryptPasswordEncoder OTP_ENCODER = new BCryptPasswordEncoder();
    private static final Duration OTP_LIFETIME = Duration.ofMinutes(10);
    private static final Duration OTP_COOLDOWN = Duration.ofSeconds(60);
    private static final Duration RESET_AUTH_LIFETIME = Duration.ofMinutes(10);

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String TEMPLATE_CODE = "PASSWORD_RESET";
    private static final String CHANNEL_EMAIL = "EMAIL";
    private static final String TOKEN_PLACEHOLDER = "__TOKEN__";

    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final UserCredentialRepository credentials;
    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAuditService loginAuditService;
    private final NotificationEventPublisher notificationPublisher;
    private final Duration tokenLifetime;
    private final String resetUrlTemplate;

    @org.springframework.beans.factory.annotation.Autowired
    public PasswordResetService(PasswordResetTokenRepository tokens,
                                UserRepository users,
                                UserCredentialRepository credentials,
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
        this.credentials = credentials;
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
            matches = users.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(normalizedEmail);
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
    public void requestHospitalOtp(UUID organizationId, String email) {
        String normalizedEmail = UserService.normalizeEmail(email);
        List<User> matches = users.findTop2ByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId);
        if (matches.size() != 1) {
            loginAuditService.record(null, organizationId, normalizedEmail,
                    "PASSWORD_RESET_OTP_REQUEST", false, "ACCOUNT_NOT_FOUND");
            return;
        }
        User user = users.findByIdForUpdate(matches.get(0).getId()).orElse(null);
        if (user == null) {
            loginAuditService.record(matches.get(0).getId(), organizationId, normalizedEmail,
                    "PASSWORD_RESET_OTP_REQUEST", false, "ACCOUNT_NOT_FOUND");
            return;
        }
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            loginAuditService.record(user.getId(), organizationId, normalizedEmail,
                    "PASSWORD_RESET_OTP_REQUEST", false, "EMPLOYMENT_" + user.getStatus());
            return;
        }
        if (!STATUS_ACTIVE.equals(user.getAccountStatus())) {
            loginAuditService.record(user.getId(), organizationId, normalizedEmail,
                    "PASSWORD_RESET_OTP_REQUEST", false, "ACCOUNT_" + user.getAccountStatus());
            return;
        }
        if (credentials.findByUserIdForUpdate(user.getId()).isEmpty()) {
            loginAuditService.record(user.getId(), organizationId, normalizedEmail,
                    "PASSWORD_RESET_OTP_REQUEST", false, "CREDENTIAL_NOT_FOUND");
            return;
        }
        Instant now = Instant.now();
        PasswordResetToken previous = tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
        if (previous != null && previous.getOtpHash() != null && previous.getLastSentAt() != null
                && previous.getLastSentAt().plus(OTP_COOLDOWN).isAfter(now)) return;
        if (previous != null && previous.getConsumedAt() == null) {
            previous.setConsumedAt(now);
            tokens.save(previous);
        }
        String otp = String.format(java.util.Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        PasswordResetToken challenge = new PasswordResetToken();
        challenge.setUserId(user.getId());
        challenge.setTokenHash(hash(generateRawToken()));
        challenge.setExpiresAt(now.plus(OTP_LIFETIME));
        challenge.setCreatedAt(now);
        challenge.setOtpHash(OTP_ENCODER.encode(otp));
        challenge.setOtpExpiresAt(now.plus(OTP_LIFETIME));
        challenge.setLastSentAt(now);
        tokens.save(challenge);
        notificationPublisher.publish(new NotificationEvent(
                organizationId, null, user.getId(), null, "HOSPITAL_PASSWORD_RESET_OTP", CHANNEL_EMAIL,
                user.getEmail(), "HOSPITAL_PASSWORD_RESET_OTP",
                Map.of("firstName", user.getFirstName() == null ? "there" : user.getFirstName(),
                        "otp", otp, "expiresInMinutes", 10),
                null, null, now));
        loginAuditService.record(user.getId(), organizationId, normalizedEmail, "PASSWORD_RESET_OTP_REQUEST", true, null);
    }

    @Transactional(noRollbackFor = BusinessValidationException.class)
    public String verifyHospitalOtp(UUID organizationId, String email, String otp) {
        return verifyHospitalOtpInternal(organizationId, email, otp, null, null).resetToken();
    }

    @Transactional(noRollbackFor = BusinessValidationException.class)
    public HospitalReauthResult verifyHospitalOtpForRecovery(
            UUID organizationId, String email, String otp, UUID authenticatedUserId, UUID sessionId) {
        if (authenticatedUserId == null || sessionId == null) throw invalidOtp();
        return verifyHospitalOtpInternal(organizationId, email, otp, authenticatedUserId, sessionId);
    }

    private HospitalReauthResult verifyHospitalOtpInternal(
            UUID organizationId, String email, String otp, UUID authenticatedUserId, UUID sessionId) {
        String normalizedEmail = UserService.normalizeEmail(email);
        List<User> matches = users.findTop2ByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId);
        if (matches.size() != 1 || !STATUS_ACTIVE.equals(matches.get(0).getStatus())
                || !STATUS_ACTIVE.equals(matches.get(0).getAccountStatus())
                || (authenticatedUserId != null && !authenticatedUserId.equals(matches.get(0).getId()))) {
            throw invalidOtp();
        }
        User user = users.findByIdForUpdate(matches.get(0).getId()).orElseThrow(PasswordResetService::invalidOtp);
        credentials.findByUserIdForUpdate(user.getId())
                .orElseThrow(PasswordResetService::invalidOtp);
        PasswordResetToken challenge = tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                .orElseThrow(PasswordResetService::invalidOtp);
        Instant now = Instant.now();
        if (challenge.getOtpHash() == null || challenge.getConsumedAt() != null
                || challenge.getVerifiedAt() != null || challenge.getOtpExpiresAt() == null
                || !challenge.getOtpExpiresAt().isAfter(now) || challenge.getOtpAttempts() >= 5) throw invalidOtp();
        if (otp == null || !otp.matches("[0-9]{6}") || !OTP_ENCODER.matches(otp, challenge.getOtpHash())) {
            challenge.setOtpAttempts(challenge.getOtpAttempts() + 1);
            tokens.save(challenge);
            throw invalidOtp();
        }
        String authorization = null;
        if (sessionId == null) {
            authorization = generateRawToken();
            challenge.setTokenHash(hash(authorization));
            challenge.setExpiresAt(now.plus(RESET_AUTH_LIFETIME));
        }
        challenge.setVerifiedAt(now);
        challenge.setOtpHash(null);
        tokens.save(challenge);
        RefreshTokenService.RecoveryCredential recovery = null;
        if (sessionId != null) {
            if (authenticatedUserId == null) throw invalidOtp();
            recovery = refreshTokenService.enrollRecovery(sessionId, user.getId(), organizationId);
        }
        return new HospitalReauthResult(authorization, sessionId, recovery);
    }

    @Transactional
    public void resetHospitalPassword(UUID organizationId, ResetPasswordRequest request) {
        String raw = request.token();
        if (raw == null || raw.isBlank() || raw.length() > 1024) throw invalidToken();
        PasswordResetToken candidate = tokens.findByTokenHash(hash(raw))
                .orElseThrow(PasswordResetService::invalidToken);
        User user = users.findByIdForUpdate(candidate.getUserId()).orElseThrow(PasswordResetService::invalidToken);
        credentials.findByUserIdForUpdate(user.getId())
                .orElseThrow(PasswordResetService::invalidToken);
        PasswordResetToken challenge = tokens.findByTokenHashForUpdate(hash(raw))
                .orElseThrow(PasswordResetService::invalidToken);
        Instant now = Instant.now();
        if (challenge.getVerifiedAt() == null || challenge.getConsumedAt() != null
                || challenge.getExpiresAt() == null || !challenge.getExpiresAt().isAfter(now)) throw invalidToken();
        if (!organizationId.equals(user.getOrganizationId()) || !STATUS_ACTIVE.equals(user.getStatus())
                || !STATUS_ACTIVE.equals(user.getAccountStatus())) throw invalidToken();
        userService.setPassword(user.getId(), request.newPassword(), false);
        refreshTokenService.revokeAllHospitalCanonical(user.getId());
        challenge.setConsumedAt(now);
        tokens.save(challenge);
        loginAuditService.record(user.getId(), organizationId, user.getEmail(), "PASSWORD_RESET", true, null);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String raw = request.token();
        if (raw == null || raw.isBlank() || raw.length() > 1024) throw invalidToken();
        String tokenHash = hash(raw);
        PasswordResetToken candidate = tokens.findByTokenHash(tokenHash)
                .orElseThrow(PasswordResetService::invalidToken);
        UUID userId = candidate.getUserId();
        if (userId == null) throw invalidToken();
        User user = users.findByIdForUpdate(userId).orElseThrow(PasswordResetService::invalidToken);
        credentials.findByUserIdForUpdate(userId);
        PasswordResetToken resetToken = tokens.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(PasswordResetService::invalidToken);
        if (!userId.equals(resetToken.getUserId())) throw invalidToken();
        if (resetToken.getVerifiedAt() != null || resetToken.getConsumedAt() != null || resetToken.getExpiresAt() == null
                || !resetToken.getExpiresAt().isAfter(Instant.now())) throw invalidToken();
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }
        userService.setPassword(user.getId(), request.newPassword(), false);
        refreshTokenService.revokeAllForPasswordResetInIdOrder(user.getId());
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

    private static BusinessValidationException invalidOtp() {
        return new BusinessValidationException("PASSWORD_RESET_OTP_INVALID", "Code is invalid or expired");
    }

    public record HospitalReauthResult(
            String resetToken,
            UUID sessionId,
            RefreshTokenService.RecoveryCredential recovery) {
        @Override public String toString() { return "HospitalReauthResult[redacted]"; }
    }
}
