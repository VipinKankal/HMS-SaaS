package com.hms.jobs;

import com.hms.patientportal.PatientPortalSessionRepository;
import com.hms.user.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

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

    public TokenCleanupJob(RefreshTokenRepository refreshTokenRepository,
                           PatientPortalSessionRepository patientPortalSessionRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.patientPortalSessionRepository = patientPortalSessionRepository;
    }

    @Transactional
    @Scheduled(fixedDelayString = "${hms.jobs.token-cleanup.fixed-delay-ms:3600000}",
            initialDelayString = "${hms.jobs.token-cleanup.initial-delay-ms:600000}")
    public void cleanupExpired() {
        Instant now = Instant.now();
        long refreshTokens = refreshTokenRepository.deleteByExpiresAtBefore(now);
        long portalSessions = patientPortalSessionRepository.deleteByExpiresAtBefore(now);
        if (refreshTokens > 0 || portalSessions > 0) {
            log.debug("Token cleanup removed {} refresh token(s) and {} portal session(s)",
                    refreshTokens, portalSessions);
        }
    }
}