package com.hms.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hms.modules.auth.service.AccessContextService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class JwtIdentityServiceTest {

    @Mock private UserRepository users;
    @Mock private UserCredentialRepository credentials;
    @Mock private AccessContextService contexts;
    @Mock private RefreshTokenRepository refreshTokens;

    private JwtIdentityService service;

    @BeforeEach
    void setUp() {
        service = new JwtIdentityService(users, credentials, contexts, refreshTokens);
    }

    private Jwt token(UUID userId, UUID organizationId, Object tokenVersion) {
        return token(userId, organizationId, tokenVersion, null);
    }

    private Jwt token(UUID userId, UUID organizationId, Object tokenVersion, UUID sessionId) {
        return token(userId, organizationId, null, tokenVersion, sessionId);
    }

    private Jwt token(UUID userId, UUID organizationId, UUID branchId, Object tokenVersion, UUID sessionId) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("userId", userId.toString())
                .claim("organizationId", organizationId.toString())
                .claim("tokenVersion", tokenVersion);
        if (branchId != null) builder.claim("branchId", branchId.toString());
        if (sessionId != null) builder.claim("sessionId", sessionId.toString());
        return builder
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
    }

    @Test
    void authenticatesTokenWithMatchingVersion() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);

        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(credential));
        when(contexts.resolve(user, null)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, null, Set.of("DOCTOR"), Set.of(), List.of(), Set.of()));

        AuthenticatedUser authenticated = service.authenticate(token(userId, organizationId, 3));

        assertThat(authenticated.userId()).isEqualTo(userId);
        assertThat(authenticated.tokenVersion()).isEqualTo(3);
    }

    @Test
    void rejectsNegativeTokenVersion() {
        assertThatThrownBy(() -> service.authenticate(
                token(UUID.randomUUID(), UUID.randomUUID(), -1)))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void rejectsNonIntegerTokenVersion() {
        assertThatThrownBy(() -> service.authenticate(
                token(UUID.randomUUID(), UUID.randomUUID(), 1.5d)))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void rejectsTokenVersionNotMatchingCredential() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(4);

        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(credential));

        assertThatThrownBy(() -> service.authenticate(token(userId, organizationId, 3)))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void rejectsBranchClaimThatDoesNotMatchServerResolvedScope() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID tokenBranch = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(1);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(credential));
        when(contexts.resolve(user, tokenBranch)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, UUID.randomUUID(), Set.of("DOCTOR"), Set.of(), List.of(), Set.of()));

        assertThatThrownBy(() -> service.authenticate(token(userId, organizationId, tokenBranch, 1, null)))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void acceptsAccessTokenWhenItsRefreshSessionIsRevoked() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(1);
        RefreshToken session = new RefreshToken();
        session.setUserId(userId);
        session.setRevokedAt(Instant.now());
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(credential));
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(contexts.resolve(user, null)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, null, Set.of("DOCTOR"), Set.of(), List.of(), Set.of()));

        assertThat(service.authenticate(token(userId, organizationId, 1, sessionId)).userId())
                .isEqualTo(userId);
    }

    @Test
    void rejectsAccessTokenAfterSessionIdleExpiry() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(1);
        RefreshToken session = new RefreshToken();
        session.setUserId(userId);
        session.setIdleExpiresAt(Instant.now().minusSeconds(1));
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(credential));
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.authenticate(token(userId, organizationId, 1, sessionId)))
                .isInstanceOf(InvalidBearerTokenException.class);
    }
}
