package com.hms.modules.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.response.SessionResponse;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.service.SessionManagementService;
import com.hms.modules.user.service.UserService;
@ExtendWith(MockitoExtension.class)
class SessionManagementServiceTest {

    @Mock private RefreshTokenRepository refreshTokens;
    @Mock private UserService userService;
    @Mock private LoginAuditService loginAuditService;

    @InjectMocks private SessionManagementService service;

    @Test
    void listsOnlyUnexpiredActiveSessionsNewestFirst() {
        UUID userId = UUID.randomUUID();
        RefreshToken active = token(userId, null, Instant.now().plusSeconds(600));
        RefreshToken expired = token(userId, null, Instant.now().minusSeconds(60));
        when(refreshTokens.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId))
                .thenReturn(List.of(active, expired));

        List<SessionResponse> sessions = service.listSessions(userId);

        assertThat(sessions).hasSize(1);
        assertThat(sessions.get(0).id()).isEqualTo(active.getId());
        assertThat(sessions.get(0).expiresAt()).isEqualTo(active.getExpiresAt());
    }

    @Test
    void revokingAnotherUsersSessionIsNotAllowedAndDoesNotRevealExistence() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        stubPlatformUser(userId);
        RefreshToken other = token(UUID.randomUUID(), null, Instant.now().plusSeconds(600));
        other.setId(sessionId);
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.revokeSession(userId, sessionId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(refreshTokens, never()).save(any());
        verify(loginAuditService, never()).record(any(), any(), any(), any(), eq(true), any());
    }

    @Test
    void revokingOwnSessionMarksItRevokedAndAudits() {
        UUID userId = UUID.randomUUID();
        stubPlatformUser(userId);
        RefreshToken own = token(userId, null, Instant.now().plusSeconds(600));
        when(refreshTokens.findByIdForUpdate(own.getId())).thenReturn(Optional.of(own));

        service.revokeSession(userId, own.getId());

        assertThat(own.getRevokedAt()).isNotNull();
        verify(refreshTokens).save(own);
        verify(loginAuditService).record(eq(userId), isNull(), isNull(), eq("SESSION_REVOKE"), eq(true), isNull());
    }

    @Test
    void unknownSessionIdIsRejected() {
        UUID sessionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        stubPlatformUser(userId);
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revokeSession(userId, sessionId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(refreshTokens, never()).save(any());
    }

    @Test
    void logoutAllRevokesEverySessionAndInvalidatesAccessTokens() {
        UUID userId = UUID.randomUUID();
        stubPlatformUser(userId);
        RefreshToken first = token(userId, null, Instant.now().plusSeconds(600));
        RefreshToken second = token(userId, null, Instant.now().plusSeconds(600));
        when(refreshTokens.findByUserIdAndRevokedAtIsNull(userId)).thenReturn(List.of(first, second));

        service.logoutAll(userId);

        assertThat(first.getRevokedAt()).isNotNull();
        assertThat(second.getRevokedAt()).isNotNull();
        verify(refreshTokens).save(first);
        verify(refreshTokens).save(second);
        verify(userService).revokeAccessTokens(userId);
        verify(loginAuditService).record(eq(userId), isNull(), isNull(), eq("LOGOUT_ALL"), eq(true), isNull());
    }

    private void stubPlatformUser(UUID userId) {
        User user = new User();
        user.setId(userId);
        when(userService.require(userId)).thenReturn(user);
    }

    private static RefreshToken token(UUID userId, Instant revokedAt, Instant expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setId(UUID.randomUUID());
        token.setUserId(userId);
        token.setTokenHash("hash-" + UUID.randomUUID());
        token.setTokenVersion(0L);
        token.setCreatedAt(Instant.now());
        token.setExpiresAt(expiresAt);
        token.setRevokedAt(revokedAt);
        return token;
    }
}