package com.hms.jobs;

import com.hms.patientportal.PatientPortalSessionRepository;
import com.hms.user.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenCleanupJobTest {

    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PatientPortalSessionRepository patientPortalSessionRepository;

    @Test
    void removesExpiredRefreshTokensAndPortalSessions() {
        when(refreshTokenRepository.deleteByExpiresAtBefore(any())).thenReturn(3L);
        when(patientPortalSessionRepository.deleteByExpiresAtBefore(any())).thenReturn(2L);

        new TokenCleanupJob(refreshTokenRepository, patientPortalSessionRepository).cleanupExpired();

        verify(refreshTokenRepository).deleteByExpiresAtBefore(any(Instant.class));
        verify(patientPortalSessionRepository).deleteByExpiresAtBefore(any(Instant.class));
    }
}