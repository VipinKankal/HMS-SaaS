package com.hms.jobs.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import com.hms.modules.patientportal.repository.PatientPortalSessionRepository;
import com.hms.modules.user.repository.PasswordResetTokenRepository;
import com.hms.modules.user.repository.RefreshTokenRepository;
/**
 * Housekeeping worker that removes expired refresh tokens and expired patient-portal sessions
 * (§56, §57). This is cross-tenant infrastructure cleanup; permanent business truth stays in the
 * database and expired credentials are simply no longer accepted.
 */
@Component
@ConditionalOnProperty(prefix = "hms.jobs.token-cleanup", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class TokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(TokenCleanupJob.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final PatientPortalSessionRepository patientPortalSessionRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    public TokenCleanupJob(RefreshTokenRepository refreshTokenRepository,
                           PatientPortalSessionRepository patientPortalSessionRepository,
                           PasswordResetTokenRepository passwordResetTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.patientPortalSessionRepository = patientPortalSessionRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
    }

    @Transactional
    @Scheduled(fixedDelayString = "${hms.jobs.token-cleanup.fixed-delay-ms:3600000}",
            initialDelayString = "${hms.jobs.token-cleanup.initial-delay-ms:600000}")
    public void cleanupExpired() {
        Instant now = Instant.now();
        long refreshTokens = refreshTokenRepository.deleteByExpiresAtBefore(now);
        long portalSessions = patientPortalSessionRepository.deleteByExpiresAtBefore(now);
        long resetTokens = passwordResetTokenRepository.deleteByExpiresAtBefore(now);
        if (refreshTokens > 0 || portalSessions > 0 || resetTokens > 0) {
            log.debug("Token cleanup removed {} refresh token(s), {} portal session(s) and {} password reset token(s)",
                    refreshTokens, portalSessions, resetTokens);
        }
    }
}