package com.hms.modules.auth;

import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.service.RefreshTokenService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class RefreshTokenServiceHostValidationTest {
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
