package com.hms.modules.user.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.user.entity.PasswordResetToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.PasswordResetTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;

@Service
public class OtpEligibilityService {

    private static final Duration OTP_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_OTP_ATTEMPTS = 5;

    private final UserRepository users;
    private final UserCredentialRepository credentials;
    private final PasswordResetTokenRepository tokens;

    public OtpEligibilityService(
            UserRepository users,
            UserCredentialRepository credentials,
            PasswordResetTokenRepository tokens) {
        this.users = users;
        this.credentials = credentials;
        this.tokens = tokens;
    }

    @Transactional
    public Decision evaluateHospitalOtp(UUID organizationId, String email) {
        String normalizedEmail = UserService.normalizeEmail(email);
        if (organizationId == null || normalizedEmail == null || normalizedEmail.isBlank()) {
            return Decision.suppressed(null, Reason.EMAIL_NOT_FOUND);
        }

        List<User> matches = users.findTop2ByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId);
        if (matches.size() != 1) {
            return Decision.suppressed(null, Reason.EMAIL_NOT_FOUND);
        }

        User user = users.findByIdForUpdate(matches.get(0).getId()).orElse(null);
        if (user == null || !organizationId.equals(user.getOrganizationId())
                || !normalizedEmail.equals(UserService.normalizeEmail(user.getEmail()))) {
            return Decision.suppressed(null, Reason.EMAIL_NOT_FOUND);
        }

        if ("PENDING_ACTIVATION".equals(user.getAccountStatus())) {
            return Decision.suppressed(user.getId(), Reason.PENDING_ACTIVATION);
        }
        if ("DISABLED".equals(user.getAccountStatus())) {
            return Decision.suppressed(user.getId(), Reason.ACCOUNT_DISABLED);
        }
        if ("SUSPENDED".equals(user.getAccountStatus())) {
            return Decision.suppressed(user.getId(), Reason.ACCOUNT_SUSPENDED);
        }
        if (!"ACTIVE".equals(user.getAccountStatus()) || !"ACTIVE".equals(user.getStatus())) {
            return Decision.suppressed(user.getId(), Reason.ACCOUNT_INACTIVE);
        }

        UserCredential credential = credentials.findByUserIdForUpdate(user.getId()).orElse(null);
        if (credential == null) {
            return Decision.suppressed(user.getId(), Reason.NO_CREDENTIALS);
        }
        Instant now = Instant.now();
        if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(now)) {
            return Decision.suppressed(user.getId(), Reason.ACCOUNT_LOCKED);
        }

        PasswordResetToken latestChallenge = tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                .orElse(null);
        if (latestChallenge != null) {
            if (latestChallenge.getOtpHash() != null && latestChallenge.getLastSentAt() != null
                    && latestChallenge.getLastSentAt().plus(OTP_COOLDOWN).isAfter(now)) {
                return Decision.suppressed(user.getId(), Reason.OTP_COOLDOWN);
            }
            if (isInProgress(latestChallenge, now)) {
                return Decision.suppressed(user.getId(), Reason.OTP_IN_PROGRESS);
            }
        }
        return Decision.eligible(user.getId());
    }

    private static boolean isInProgress(PasswordResetToken challenge, Instant now) {
        if (challenge.getConsumedAt() != null) {
            return false;
        }
        if (challenge.getVerifiedAt() != null) {
            return challenge.getExpiresAt() != null && challenge.getExpiresAt().isAfter(now);
        }
        return challenge.getOtpHash() != null
                && challenge.getOtpExpiresAt() != null
                && challenge.getOtpExpiresAt().isAfter(now)
                && challenge.getOtpAttempts() < MAX_OTP_ATTEMPTS;
    }

    public enum Reason {
        EMAIL_NOT_FOUND,
        PENDING_ACTIVATION,
        NO_CREDENTIALS,
        ACCOUNT_INACTIVE,
        ACCOUNT_DISABLED,
        ACCOUNT_SUSPENDED,
        ACCOUNT_LOCKED,
        OTP_COOLDOWN,
        OTP_IN_PROGRESS
    }

    public record Decision(boolean eligible, UUID userId, Reason reason) {
        private static Decision eligible(UUID userId) {
            return new Decision(true, userId, null);
        }

        private static Decision suppressed(UUID userId, Reason reason) {
            return new Decision(false, userId, reason);
        }
    }
}
