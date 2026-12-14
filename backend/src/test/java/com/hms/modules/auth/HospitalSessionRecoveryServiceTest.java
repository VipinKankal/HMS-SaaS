package com.hms.modules.auth;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.HospitalSessionRecoveryService;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.RefreshToken.SessionProtocol;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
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

class HospitalSessionRecoveryServiceTest {

    @Test
    void recoveryLogoutRejectsMissingProofBeforeLoadingSession() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);

        assertThatThrownBy(() -> service.revoke(UUID.randomUUID(), UUID.randomUUID(), null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Recovery logout could not be completed");

        verifyNoInteractions(refreshTokens, users, credentials, auditService);
    }

    @Test
    void recoveryLogoutRejectsLegacySessionBeforeRevokingOrAuditing() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoverySession(userId, sessionId, SessionProtocol.LEGACY);
        User user = hospitalUser(userId, organizationId);
        UserCredential credential = credential(userId, session.getTokenVersion());
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.revoke(sessionId, organizationId, "recovery-proof"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Recovery logout could not be completed");

        verify(refreshTokens, never()).save(session);
        verify(auditService, never()).recordRecoveryRevocation(any(), any(), any(), any());
    }

    @Test
    void recoveryLogoutLocksAndAuditsOnlyTheExactHospitalV2Session() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoverySession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        User user = hospitalUser(userId, organizationId);
        UserCredential credential = credential(userId, session.getTokenVersion());
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThat(service.revoke(sessionId, organizationId, "recovery-proof")).isTrue();

        assertThat(session.getRevokedAt()).isNotNull();
        var order = inOrder(refreshTokens, users, credentials, auditService);
        order.verify(refreshTokens).findById(sessionId);
        order.verify(users).findByIdForUpdate(userId);
        order.verify(credentials).findByUserIdForUpdate(userId);
        order.verify(refreshTokens).findByIdForUpdate(sessionId);
        order.verify(refreshTokens).save(session);
        order.verify(auditService).recordRecoveryRevocation(eq(organizationId), eq(userId), eq(sessionId), any());
        verify(auditService, times(1)).recordRecoveryRevocation(any(), any(), any(), any());
        assertThat(session.getSessionProtocol()).isEqualTo(SessionProtocol.HOSPITAL_V2);
    }

    @Test
    void recoveryLogoutRejectsInvalidProofWithoutRevokingOrAuditing() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoverySession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        User user = hospitalUser(userId, organizationId);
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential(userId, 3)));
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.revoke(sessionId, organizationId, "wrong-proof"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Recovery logout could not be completed");

        assertThat(session.getRevokedAt()).isNull();
        verify(refreshTokens, never()).save(session);
        verify(auditService, never()).recordRecoveryRevocation(any(), any(), any(), any());
    }

    @Test
    void expiredProofIsRejectedEvenForAnAlreadyRevokedSession() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoverySession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        session.setRecoveryExpiresAt(Instant.now().minusSeconds(1));
        session.setRevokedAt(Instant.now().minusSeconds(2));
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(hospitalUser(userId, organizationId)));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential(userId, 3)));
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.revoke(sessionId, organizationId, "recovery-proof"))
                .isInstanceOf(UnauthorizedException.class);

        verify(refreshTokens, never()).save(session);
        verify(auditService, never()).recordRecoveryRevocation(any(), any(), any(), any());
    }

    @Test
    void validProofForAlreadyRevokedSessionDoesNotCreateAnotherAuditEvent() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoverySession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        session.setRevokedAt(Instant.now().minusSeconds(1));
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(hospitalUser(userId, organizationId)));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential(userId, 3)));
        when(refreshTokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThat(service.revoke(sessionId, organizationId, "recovery-proof")).isFalse();

        verify(refreshTokens, never()).save(session);
        verify(auditService, never()).recordRecoveryRevocation(any(), any(), any(), any());
    }

    @Test
    void recoveryLogoutRejectsTenantMismatchBeforeCredentialOrSessionLocks() {
        var refreshTokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var auditService = mock(AuditService.class);
        var service = new HospitalSessionRecoveryService(refreshTokens, users, credentials, auditService);
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoverySession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        when(refreshTokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(hospitalUser(userId, UUID.randomUUID())));

        assertThatThrownBy(() -> service.revoke(sessionId, UUID.randomUUID(), "recovery-proof"))
                .isInstanceOf(UnauthorizedException.class);

        verify(credentials, never()).findByUserIdForUpdate(any());
        verify(refreshTokens, never()).findByIdForUpdate(any());
        verify(auditService, never()).recordRecoveryRevocation(any(), any(), any(), any());
    }

    private static RefreshToken recoverySession(UUID userId, UUID sessionId, SessionProtocol protocol) {
        Instant issuedAt = Instant.now().minusSeconds(60);
        RefreshToken token = new RefreshToken();
        token.setId(sessionId);
        token.setUserId(userId);
        token.setTokenVersion(3);
        token.setTokenHash("stored-refresh-hash");
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        token.setSessionProtocol(protocol);
        token.setRecoverySecretHash(sha256Hex("recovery-proof"));
        token.setRecoveryIssuedAt(issuedAt);
        token.setRecoveryExpiresAt(issuedAt.plusSeconds(30L * 24 * 60 * 60));
        return token;
    }

    private static User hospitalUser(UUID userId, UUID organizationId) {
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        return user;
    }

    private static UserCredential credential(UUID userId, long tokenVersion) {
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(tokenVersion);
        return credential;
    }

    private static String sha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }
}
