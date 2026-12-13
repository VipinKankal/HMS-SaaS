package com.hms.modules.auth;

import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.service.RefreshTokenService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class RefreshTokenServiceHostValidationTest {
    @Test
    void superAdminSessionsUseFifteenMinuteIdleAndEightHourAbsoluteTimeouts() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(7);
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> {
            RefreshToken saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        RefreshTokenService.IssuedRefreshToken issued = service.issueSuperAdmin(userId);

        var saved = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(saved.capture());
        RefreshToken session = saved.getValue();
        assertThat(session.getIdleExpiresAt())
                .isEqualTo(session.getLastActivityAt().plus(Duration.ofMinutes(15)));
        assertThat(Duration.between(session.getLastActivityAt(), session.getAbsoluteExpiresAt()))
                .isBetween(Duration.ofHours(8).minusSeconds(1), Duration.ofHours(8));
        assertThat(issued.sessionId()).isEqualTo(session.getId());
    }

    @Test
    void expiredSuperAdminIdleOrAbsoluteSessionIsRevokedAndRejected() {
        var fixture = fixture();
        Instant now = Instant.now();
        fixture.token().setAbsoluteExpiresAt(now.plus(Duration.ofHours(1)));
        fixture.token().setIdleExpiresAt(now.minusSeconds(1));

        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
        assertThat(fixture.token().getRevokedAt()).isNotNull();

        fixture.token().setRevokedAt(null);
        fixture.token().setAbsoluteExpiresAt(now.minusSeconds(1));
        fixture.token().setIdleExpiresAt(now.plus(Duration.ofMinutes(5)));
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
        assertThat(fixture.token().getRevokedAt()).isNotNull();
    }

    @Test
    void hostAwareRefreshValidationDoesNotExtendIdleSessionBeforeHostPolicyPasses() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        Instant lastActivity = Instant.now().minusSeconds(60);
        Instant idleExpiry = Instant.now().plusSeconds(300);
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(hash("raw-token"));
        token.setTokenVersion(4);
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        token.setAbsoluteExpiresAt(Instant.now().plusSeconds(7200));
        token.setIdleExpiresAt(idleExpiry);
        token.setLastActivityAt(lastActivity);
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(4);
        when(tokens.findByTokenHashForUpdate(hash("raw-token"))).thenReturn(Optional.of(token));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));

        assertThat(service.requireActiveForRefresh("raw-token")).isSameAs(token);

        assertThat(token.getLastActivityAt()).isEqualTo(lastActivity);
        assertThat(token.getIdleExpiresAt()).isEqualTo(idleExpiry);
        verify(tokens, never()).save(token);
    }

    @Test
    void existingActiveSessionValidationStillExtendsIdleActivityForOtherCallers() {
        var fixture = fixture();
        Instant previousActivity = Instant.now().minusSeconds(60);
        Instant previousIdleExpiry = Instant.now().plusSeconds(300);
        fixture.token().setAbsoluteExpiresAt(Instant.now().plusSeconds(7200));
        fixture.token().setIdleExpiresAt(previousIdleExpiry);
        fixture.token().setLastActivityAt(previousActivity);

        fixture.service().requireActive("raw-token");

        assertThat(fixture.token().getLastActivityAt()).isAfter(previousActivity);
        assertThat(fixture.token().getIdleExpiresAt()).isAfter(previousIdleExpiry);
        verify(fixture.tokens()).save(fixture.token());
    }

    @Test
    void invalidExpiredAndRevokedRefreshTokensAreRejected() {
        var fixture = fixture();
        when(fixture.tokens().findByTokenHashForUpdate(hash("raw-token"))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        fixture.token().setExpiresAt(Instant.now().minusSeconds(1));
        when(fixture.tokens().findByTokenHashForUpdate(hash("raw-token"))).thenReturn(Optional.of(fixture.token()));
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        fixture.token().setExpiresAt(Instant.now().plusSeconds(3600));
        fixture.token().setRevokedAt(Instant.now());
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
    }

    @Test
    void reusedRefreshTokenAndTokenVersionMismatchAreRejected() {
        var fixture = fixture();
        UserCredential credential = new UserCredential();
        credential.setUserId(fixture.token().getUserId());
        credential.setTokenVersion(3);
        when(fixture.credentials().findByUserIdForUpdate(fixture.token().getUserId()))
                .thenReturn(Optional.of(credential));
        when(fixture.tokens().findByTokenHashForUpdate(hash("raw-token")))
                .thenReturn(Optional.of(fixture.token()));

        fixture.token().setRevokedAt(Instant.now());
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        fixture.token().setRevokedAt(null);
        fixture.token().setTokenVersion(2);
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
    }

    @Test
    void hospitalRotationKeepsSessionIdAndAdvancesOnlyTheGenerationFingerprint() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken token = new RefreshToken();
        token.setId(sessionId);
        token.setUserId(userId);
        token.setTokenVersion(3);
        token.setTokenHash(hash("old-raw-token"));
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(token));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));

        RefreshTokenService.IssuedRefreshToken rotated = service.rotateHospitalInPlace(token);

        assertThat(rotated.sessionId()).isEqualTo(sessionId);
        assertThat(rotated.rawToken()).isNotEqualTo("old-raw-token");
        assertThat(token.getTokenHash()).isEqualTo(hash(rotated.rawToken()));
        assertThat(rotated.generationFingerprint())
                .isEqualTo(RefreshTokenService.generationFingerprint(token.getTokenHash()))
                .isNotEqualTo(hash("old-raw-token"));
        verify(tokens).save(token);
    }

    @Test
    void activeGenerationRequiresTheMatchingUnrevokedSession() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken token = new RefreshToken();
        token.setId(sessionId);
        token.setUserId(userId);
        token.setTokenVersion(3);
        token.setTokenHash(hash("current-refresh-token"));
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(token));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        String generation = RefreshTokenService.generationFingerprint(token.getTokenHash());

        assertThat(service.requireActiveGeneration(sessionId, userId, generation)).isEqualTo(generation);
        assertThatThrownBy(() -> service.requireActiveGeneration(
                sessionId, userId, RefreshTokenService.generationFingerprint(hash("previous-refresh-token"))))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        token.setRevokedAt(Instant.now());
        assertThatThrownBy(() -> service.requireActiveGeneration(sessionId, userId, generation))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
        verify(tokens, org.mockito.Mockito.times(3)).findByIdForUpdate(sessionId);
    }

    @Test
    void hospitalLogoutRequiresTheRefreshCookieToMatchTheLockedSession() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = new RefreshToken();
        session.setId(sessionId);
        session.setUserId(userId);
        session.setTokenVersion(3);
        session.setTokenHash(hash("matching-refresh-cookie"));
        session.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));

        assertThat(service.requireHospitalLogoutSession(sessionId, "matching-refresh-cookie"))
                .isSameAs(session);
        assertThatThrownBy(() -> service.requireHospitalLogoutSession(sessionId, "another-session-cookie"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh session is invalid");
        assertThatThrownBy(() -> service.requireHospitalLogoutSession(sessionId, ""))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh session is invalid");
        assertThat(session.getRevokedAt()).isNull();
        verify(tokens, times(2)).findByIdForUpdate(sessionId);
        verify(tokens, never()).save(session);
    }

    @Test
    void hospitalLogoutRejectsExpiredSessionsAndAcceptsOnlyTheMatchingRevokedSessionForRetry() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = new RefreshToken();
        session.setId(sessionId);
        session.setUserId(userId);
        session.setTokenVersion(3);
        session.setTokenHash(hash("matching-refresh-cookie"));
        session.setExpiresAt(Instant.now().minusSeconds(1));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.requireHospitalLogoutSession(sessionId, "matching-refresh-cookie"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh session is invalid");
        assertThat(session.getRevokedAt()).isNull();

        session.setExpiresAt(Instant.now().plusSeconds(3600));
        session.setRevokedAt(Instant.now());
        assertThat(service.requireHospitalLogoutSession(sessionId, "matching-refresh-cookie"))
                .isSameAs(session);
        assertThatThrownBy(() -> service.requireHospitalLogoutSession(sessionId, "another-session-cookie"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh session is invalid");
        verify(tokens, never()).save(session);
    }

    @Test
    void reportsAStaleHospitalTokenWithoutRevokingItsCurrentSession() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken current = new RefreshToken();
        current.setId(sessionId);
        current.setUserId(userId);
        current.setTokenVersion(2);
        current.setTokenHash(hash("current-token"));
        current.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(2);
        when(tokens.findByTokenHashForUpdate(hash("previous-token"))).thenReturn(Optional.empty());
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(current));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));

        assertThatThrownBy(() -> service.requireActiveForHospitalRefresh("previous-token", sessionId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh token was already rotated");

        assertThat(current.getRevokedAt()).isNull();
        verify(tokens, never()).save(current);
    }

    @Test
    void inPlaceHospitalRotationRejectsPlatformSessions() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, mock(UserCredentialRepository.class));
        RefreshToken platformSession = new RefreshToken();
        platformSession.setId(UUID.randomUUID());
        platformSession.setTokenHash(hash("platform-token"));
        platformSession.setExpiresAt(Instant.now().plusSeconds(3600));
        platformSession.setAbsoluteExpiresAt(Instant.now().plusSeconds(7200));
        when(tokens.findByIdForUpdate(platformSession.getId())).thenReturn(Optional.of(platformSession));

        assertThatThrownBy(() -> service.rotateHospitalInPlace(platformSession))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        verify(tokens, never()).save(platformSession);
    }

    private static Fixture fixture() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(hash("raw-token"));
        token.setTokenVersion(3);
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        when(tokens.findByTokenHashForUpdate(hash("raw-token"))).thenReturn(Optional.of(token));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        return new Fixture(tokens, credentials, service, token);
    }

    private record Fixture(RefreshTokenRepository tokens, UserCredentialRepository credentials,
                           RefreshTokenService service, RefreshToken token) { }

    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new AssertionError(exception);
        }
    }
}
