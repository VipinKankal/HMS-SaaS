package com.hms.modules.auth;

import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.RefreshToken.SessionProtocol;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserRepository;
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
        assertThat(session.getSessionProtocol()).isEqualTo(SessionProtocol.LEGACY);
        assertThat(session.getIdleExpiresAt())
                .isEqualTo(session.getLastActivityAt().plus(Duration.ofMinutes(15)));
        assertThat(Duration.between(session.getLastActivityAt(), session.getAbsoluteExpiresAt()))
                .isBetween(Duration.ofHours(8).minusSeconds(1), Duration.ofHours(8));
        assertThat(issued.sessionId()).isEqualTo(session.getId());
    }

    @Test
    void ordinaryIssueDefaultsToLegacyProtocol() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(1);
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> {
            RefreshToken saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        service.issue(userId);

        var saved = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(saved.capture());
        assertThat(saved.getValue().getSessionProtocol()).isEqualTo(SessionProtocol.LEGACY);
    }

    @Test
    void hospitalV2IssueRequiresTenantUserAndSetsProtocolOnNewSession() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        UserRepository users = mock(UserRepository.class);
        AuditService auditService = mock(AuditService.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials, users, auditService);
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(4);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> {
            RefreshToken saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        service.issueHospitalV2(userId);

        var saved = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(saved.capture());
        assertThat(saved.getValue().getSessionProtocol()).isEqualTo(SessionProtocol.HOSPITAL_V2);
        var lockOrder = inOrder(users, credentials);
        lockOrder.verify(users).findByIdForUpdate(userId);
        lockOrder.verify(credentials).findByUserIdForUpdate(userId);
    }

    @Test
    void hospitalV2IssueRejectsPlatformUser() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        User platformUser = new User();
        platformUser.setId(userId);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(platformUser));

        assertThatThrownBy(() -> service.issueHospitalV2(userId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        verify(credentials, never()).findByUserIdForUpdate(userId);
        verify(tokens, never()).save(any(RefreshToken.class));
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
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        Instant lastActivity = Instant.now().minusSeconds(60);
        Instant idleExpiry = Instant.now().plusSeconds(300);
        RefreshToken token = new RefreshToken();
        token.setId(UUID.randomUUID());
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
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
        when(tokens.findByTokenHash(hash("raw-token"))).thenReturn(Optional.of(token));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.findByIdForUpdate(token.getId())).thenReturn(Optional.of(token));
        when(tokens.existsByIdAndTokenHashAndRevokedAtIsNull(token.getId(), hash("raw-token"))).thenReturn(true);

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
        when(fixture.tokens().findByTokenHash(hash("raw-token"))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> fixture.service().requireActiveForRefresh("raw-token"))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        when(fixture.tokens().findByTokenHash(hash("raw-token"))).thenReturn(Optional.of(fixture.token()));
        fixture.token().setExpiresAt(Instant.now().minusSeconds(1));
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
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken token = new RefreshToken();
        token.setId(sessionId);
        token.setUserId(userId);
        token.setTokenVersion(3);
        token.setTokenHash(hash("old-raw-token"));
        token.setSessionProtocol(SessionProtocol.HOSPITAL_V2);
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);
        when(tokens.findById(sessionId)).thenReturn(Optional.of(token));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(token));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));

        RefreshTokenService.IssuedRefreshToken rotated = service.rotateHospitalInPlace(token);

        assertThat(rotated.sessionId()).isEqualTo(sessionId);
        assertThat(rotated.rawToken()).isNotEqualTo("old-raw-token");
        assertThat(token.getTokenHash()).isEqualTo(hash(rotated.rawToken()));
        assertThat(rotated.generationFingerprint())
                .isEqualTo(RefreshTokenService.generationFingerprint(token.getTokenHash()))
                .isNotEqualTo(hash("old-raw-token"));
        assertThat(token.getSessionProtocol()).isEqualTo(SessionProtocol.HOSPITAL_V2);
        verify(tokens).save(token);
    }

    @Test
    void generalRotationPreservesTheExistingProtocol() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        RefreshTokenService service = new RefreshTokenService(tokens, 30, credentials);
        UUID userId = UUID.randomUUID();
        RefreshToken current = new RefreshToken();
        current.setId(UUID.randomUUID());
        current.setUserId(userId);
        current.setTokenVersion(2);
        current.setTokenHash(hash("hospital-v2-token"));
        current.setSessionProtocol(SessionProtocol.HOSPITAL_V2);
        current.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(2);
        when(tokens.findByTokenHashForUpdate(current.getTokenHash())).thenReturn(Optional.of(current));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> {
            RefreshToken saved = invocation.getArgument(0);
            if (saved.getId() == null) saved.setId(UUID.randomUUID());
            return saved;
        });

        service.rotate(current);

        var saved = org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(1).getSessionProtocol()).isEqualTo(SessionProtocol.HOSPITAL_V2);
    }

    @Test
    void recoveryEnrollmentRejectsLockedLegacySession() {
        var tokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var service = new RefreshTokenService(tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoveryEligibleSession(userId, sessionId, SessionProtocol.LEGACY);
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(session.getTokenVersion());
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.enrollRecovery(sessionId, userId, organizationId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        var lockOrder = inOrder(users, credentials, tokens);
        lockOrder.verify(tokens).findById(sessionId);
        lockOrder.verify(users).findByIdForUpdate(userId);
        lockOrder.verify(credentials).findByUserIdForUpdate(userId);
        lockOrder.verify(tokens).findByIdForUpdate(sessionId);
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void recoveryEnrollmentRejectsSessionOwnedByAnotherUser() {
        var tokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var service = new RefreshTokenService(tokens, 30, credentials, users, mock(AuditService.class));
        UUID authenticatedUserId = UUID.randomUUID();
        UUID sessionOwnerId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoveryEligibleSession(
                sessionOwnerId, sessionId, SessionProtocol.HOSPITAL_V2);
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.enrollRecovery(sessionId, authenticatedUserId, organizationId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        verify(users, never()).findByIdForUpdate(any());
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void recoveryEnrollmentRejectsOrganizationMismatch() {
        var tokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var service = new RefreshTokenService(tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoveryEligibleSession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        user.setStatus("ACTIVE");
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.enrollRecovery(sessionId, userId, organizationId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);

        verify(credentials, never()).findByUserIdForUpdate(any());
        verify(tokens, never()).findByIdForUpdate(any());
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void recoveryEnrollmentAcceptsOnlyTheLockedHospitalV2Session() {
        var tokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var service = new RefreshTokenService(tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoveryEligibleSession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(session.getTokenVersion());
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var issued = service.enrollRecovery(sessionId, userId, organizationId);

        assertThat(session.getSessionProtocol()).isEqualTo(SessionProtocol.HOSPITAL_V2);
        assertThat(session.getRecoverySecretHash()).hasSize(64);
        assertThat(issued.secret()).isNotBlank();
        assertThat(session.getRecoveryExpiresAt()).isEqualTo(issued.expiresAt());
    }

    @Test
    void recoveryReenrollmentRotatesTheExistingProof() {
        var tokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var service = new RefreshTokenService(tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoveryEligibleSession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        session.setRecoverySecretHash(hash("previous-proof"));
        session.setRecoveryIssuedAt(Instant.now().minusSeconds(10));
        session.setRecoveryExpiresAt(Instant.now().plusSeconds(10));
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(session.getTokenVersion());
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var issued = service.enrollRecovery(sessionId, userId, organizationId);

        assertThat(session.getRecoverySecretHash()).isNotEqualTo(hash("previous-proof"));
        assertThat(session.getRecoverySecretHash()).isEqualTo(hash(issued.secret()));
        assertThat(session.getRecoveryExpiresAt()).isEqualTo(issued.expiresAt());
        assertThat(issued.expiresAt()).isEqualTo(session.getRecoveryIssuedAt().plusSeconds(30L * 24 * 60 * 60));
    }

    @Test
    void recoveryEnrollmentRechecksSessionExpiryAfterLockWait() throws InterruptedException {
        var tokens = mock(RefreshTokenRepository.class);
        var users = mock(UserRepository.class);
        var credentials = mock(UserCredentialRepository.class);
        var service = new RefreshTokenService(tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = recoveryEligibleSession(userId, sessionId, SessionProtocol.HOSPITAL_V2);
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(session.getTokenVersion());
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenAnswer(invocation -> {
            Thread.sleep(25);
            session.setExpiresAt(Instant.now());
            return Optional.of(credential);
        });
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.enrollRecovery(sessionId, userId, organizationId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void activeGenerationRequiresTheMatchingUnrevokedSession() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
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
        when(tokens.findById(sessionId)).thenReturn(Optional.of(token));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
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
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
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
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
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
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken session = new RefreshToken();
        session.setId(sessionId);
        session.setUserId(userId);
        session.setTokenVersion(3);
        session.setTokenHash(hash("matching-refresh-cookie"));
        session.setExpiresAt(Instant.now().minusSeconds(1));
        when(tokens.findById(sessionId)).thenReturn(Optional.of(session));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(credentials.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(new UserCredential()));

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
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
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
        when(tokens.findByTokenHash(hash("previous-token"))).thenReturn(Optional.empty());
        when(tokens.findById(sessionId)).thenReturn(Optional.of(current));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(current));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.existsByIdAndRevokedAtIsNull(sessionId)).thenReturn(true);

        assertThatThrownBy(() -> service.requireActiveForHospitalRefresh("previous-token", sessionId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh token was already rotated");

        assertThat(current.getRevokedAt()).isNull();
        verify(tokens, never()).save(current);
    }

    @Test
    void matchedHospitalTokenIsRecheckedAfterWaitingForTheSessionLock() {
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        UserCredentialRepository credentials = mock(UserCredentialRepository.class);
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        RefreshToken candidate = new RefreshToken();
        candidate.setId(sessionId);
        candidate.setUserId(userId);
        candidate.setTokenHash(hash("previous-token"));
        RefreshToken current = new RefreshToken();
        current.setId(sessionId);
        current.setUserId(userId);
        current.setTokenHash(hash("current-token"));
        current.setTokenVersion(2);
        current.setExpiresAt(Instant.now().plusSeconds(3600));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(2);
        when(tokens.findByTokenHash(hash("previous-token"))).thenReturn(Optional.of(candidate));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(tokens.findByIdForUpdate(sessionId)).thenReturn(Optional.of(current));
        when(tokens.existsByIdAndRevokedAtIsNull(sessionId)).thenReturn(true);

        assertThatThrownBy(() -> service.requireActiveForHospitalRefresh("previous-token", sessionId))
                .isInstanceOf(com.hms.common.exception.UnauthorizedException.class)
                .hasMessage("Refresh token was already rotated");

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
        UserRepository users = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(
                tokens, 30, credentials, users, mock(AuditService.class));
        UUID userId = UUID.randomUUID();
        RefreshToken token = new RefreshToken();
        token.setId(UUID.randomUUID());
        token.setUserId(userId);
        token.setTokenHash(hash("raw-token"));
        token.setTokenVersion(3);
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        when(tokens.findByTokenHash(hash("raw-token"))).thenReturn(Optional.of(token));
        when(tokens.findByIdForUpdate(token.getId())).thenReturn(Optional.of(token));
        lenient().when(tokens.existsByIdAndTokenHashAndRevokedAtIsNull(token.getId(), hash("raw-token")))
                .thenReturn(true);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(new User()));
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(3);
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        return new Fixture(tokens, credentials, service, token);
    }

    private record Fixture(RefreshTokenRepository tokens, UserCredentialRepository credentials,
                           RefreshTokenService service, RefreshToken token) { }

    private static RefreshToken recoveryEligibleSession(UUID userId, UUID sessionId, SessionProtocol protocol) {
        RefreshToken token = new RefreshToken();
        token.setId(sessionId);
        token.setUserId(userId);
        token.setTokenVersion(5);
        token.setTokenHash(hash("recovery-refresh-token"));
        token.setSessionProtocol(protocol);
        token.setExpiresAt(Instant.now().plusSeconds(3600));
        return token;
    }

    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new AssertionError(exception);
        }
    }
}
