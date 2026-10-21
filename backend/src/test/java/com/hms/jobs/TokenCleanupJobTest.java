package com.hms.jobs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.jobs.task.TokenCleanupJob;
import com.hms.modules.patientportal.repository.PatientPortalSessionRepository;
import com.hms.modules.user.repository.PasswordResetTokenRepository;
import com.hms.modules.user.repository.RefreshTokenRepository;
@ExtendWith(MockitoExtension.class)
class TokenCleanupJobTest {

    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PatientPortalSessionRepository patientPortalSessionRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;

    @Test
    void removesExpiredRefreshTokensAndPortalSessionsAndResetTokens() {
        when(refreshTokenRepository.deleteByExpiresAtBefore(any())).thenReturn(3L);
        when(patientPortalSessionRepository.deleteByExpiresAtBefore(any())).thenReturn(2L);
        when(passwordResetTokenRepository.deleteByExpiresAtBefore(any())).thenReturn(1L);

        new TokenCleanupJob(refreshTokenRepository, patientPortalSessionRepository, passwordResetTokenRepository)
                .cleanupExpired();

        verify(refreshTokenRepository).deleteByExpiresAtBefore(any(Instant.class));
        verify(patientPortalSessionRepository).deleteByExpiresAtBefore(any(Instant.class));
        verify(passwordResetTokenRepository).deleteByExpiresAtBefore(any(Instant.class));
    }
}