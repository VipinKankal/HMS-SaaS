package com.hms.modules.patientportal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.patientportal.config.PatientPortalProperties;
import com.hms.modules.patientportal.dto.request.PatientPortalLoginRequest;
import com.hms.modules.patientportal.dto.response.PortalLoginResponse;
import com.hms.modules.patientportal.entity.PatientPortalAccount;
import com.hms.modules.patientportal.entity.PatientPortalCredential;
import com.hms.modules.patientportal.entity.PatientPortalSession;
import com.hms.modules.patientportal.entity.PortalSession;
import com.hms.modules.patientportal.repository.PatientPortalAccountRepository;
import com.hms.modules.patientportal.repository.PatientPortalCredentialRepository;
import com.hms.modules.patientportal.repository.PatientPortalSessionRepository;
import com.hms.modules.patientportal.service.PatientPortalAuthService;
@ExtendWith(MockitoExtension.class)
class PatientPortalAuthServiceTest {

    @Mock
    private PatientPortalAccountRepository accountRepository;
    @Mock
    private PatientPortalCredentialRepository credentialRepository;
    @Mock
    private PatientPortalSessionRepository sessionRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditService auditService;

    private PatientPortalAuthService service() { org.mockito.Mockito.lenient().when(accountRepository.patientBelongsToOrganization(any(), any())).thenReturn(true);
        return new PatientPortalAuthService(
                accountRepository, credentialRepository, sessionRepository,
                passwordEncoder, new PatientPortalProperties(), auditService);
    }

    private static PatientPortalAccount account(UUID patientId) {
        PatientPortalAccount account = new PatientPortalAccount();
        account.setId(UUID.randomUUID());
        account.setPatientId(patientId);
        account.setOrganizationId(UUID.randomUUID());
        account.setEmail("patient@example.com");
        account.setStatus("ACTIVE");
        return account;
    }

    private static PatientPortalCredential credential() {
        PatientPortalCredential credential = new PatientPortalCredential();
        credential.setId(UUID.randomUUID());
        credential.setPortalAccountId(UUID.randomUUID());
        credential.setPasswordHash("hash");
        credential.setFailedAttempts(0);
        return credential;
    }

    @Test
    void loginSuccessIssuesOpaqueSession() {
        UUID patientId = UUID.randomUUID();
        PatientPortalAccount account = account(patientId);
        PatientPortalCredential credential = credential();
        credential.setPortalAccountId(account.getId());
        when(accountRepository.findByEmailIgnoreCase("patient@example.com")).thenReturn(Optional.of(account));
        when(credentialRepository.findForUpdateByPortalAccountId(account.getId())).thenReturn(Optional.of(credential));
        when(passwordEncoder.matches("secret", "hash")).thenReturn(true);

        PortalLoginResponse response = service().login(new PatientPortalLoginRequest("patient@example.com", "secret"));

        assertNotNull(response.token());
        assertEquals(account.getId(), response.accountId());
        assertEquals(patientId, response.patientId());
        assertNotNull(response.expiresAt());
        verify(credentialRepository).save(argThat(saved -> saved.getFailedAttempts() != null && saved.getFailedAttempts() == 0));
        verify(sessionRepository).save(argThat(saved -> saved.getExpiresAt().equals(response.expiresAt())
                && saved.getTokenHash() != null && !saved.getTokenHash().equals(response.token())));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void loginRejectsUnknownAccount() {
        when(accountRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        UnauthorizedException exception = assertThrows(UnauthorizedException.class,
                () -> service().login(new PatientPortalLoginRequest("nobody@example.com", "secret")));

        assertEquals("PORTAL_LOGIN_INVALID", exception.getCode());
        verifyNoInteractions(sessionRepository);
    }

    @Test
    void loginRejectsWrongPasswordAndIncrementsAttempts() {
        PatientPortalAccount account = account(UUID.randomUUID());
        PatientPortalCredential credential = credential();
        credential.setPortalAccountId(account.getId());
        when(accountRepository.findByEmailIgnoreCase("patient@example.com")).thenReturn(Optional.of(account));
        when(credentialRepository.findForUpdateByPortalAccountId(account.getId())).thenReturn(Optional.of(credential));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        UnauthorizedException exception = assertThrows(UnauthorizedException.class,
                () -> service().login(new PatientPortalLoginRequest("patient@example.com", "wrong")));

        assertEquals("PORTAL_LOGIN_INVALID", exception.getCode());
        assertEquals(1, credential.getFailedAttempts());
        verify(credentialRepository).save(credential);
        verify(sessionRepository, never()).save(any(PatientPortalSession.class));
    }

    @Test
    void loginLocksAccountAfterMaxFailures() {
        PatientPortalAccount account = account(UUID.randomUUID());
        PatientPortalCredential credential = credential();
        credential.setPortalAccountId(account.getId());
        credential.setFailedAttempts(4);
        when(accountRepository.findByEmailIgnoreCase("patient@example.com")).thenReturn(Optional.of(account));
        when(credentialRepository.findForUpdateByPortalAccountId(account.getId())).thenReturn(Optional.of(credential));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThrows(UnauthorizedException.class,
                () -> service().login(new PatientPortalLoginRequest("patient@example.com", "wrong")));

        assertEquals(5, credential.getFailedAttempts());
        assertNotNull(credential.getLockedUntil());
        verify(credentialRepository).save(credential);
    }

    @Test
    void loginRejectsLockedAccount() {
        PatientPortalAccount account = account(UUID.randomUUID());
        PatientPortalCredential credential = credential();
        credential.setPortalAccountId(account.getId());
        credential.setLockedUntil(Instant.now().plusSeconds(600));
        when(accountRepository.findByEmailIgnoreCase("patient@example.com")).thenReturn(Optional.of(account));
        when(credentialRepository.findForUpdateByPortalAccountId(account.getId())).thenReturn(Optional.of(credential));

        UnauthorizedException exception = assertThrows(UnauthorizedException.class,
                () -> service().login(new PatientPortalLoginRequest("patient@example.com", "secret")));

        assertEquals("PORTAL_ACCOUNT_LOCKED", exception.getCode());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void requireSessionResolvesActiveAccount() {
        PatientPortalAccount account = account(UUID.randomUUID());
        PatientPortalSession session = new PatientPortalSession();
        session.setId(UUID.randomUUID());
        session.setPortalAccountId(account.getId());
        session.setTokenHash("hash");
        session.setExpiresAt(Instant.now().plusSeconds(3600));
        when(sessionRepository.findByTokenHash(anyString())).thenReturn(Optional.of(session));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));

        PortalSession portal = service().requireSession("Bearer abc123");

        assertEquals(account.getId(), portal.accountId());
        assertEquals(account.getPatientId(), portal.patientId());
        assertEquals(account.getOrganizationId(), portal.organizationId());
        verify(sessionRepository).save(argThat(saved -> saved.getLastUsedAt() != null));
    }

    @Test
    void requireSessionRejectsMissingOrInvalidSession() {
        when(sessionRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        UnauthorizedException invalid = assertThrows(UnauthorizedException.class,
                () -> service().requireSession("Bearer abc123"));
        assertEquals("PORTAL_SESSION_INVALID", invalid.getCode());

        UnauthorizedException missing = assertThrows(UnauthorizedException.class,
                () -> service().requireSession(null));
        assertEquals("PORTAL_SESSION_REQUIRED", missing.getCode());
    }

    @Test
    void requireSessionRejectsExpiredSession() {
        PatientPortalAccount account = account(UUID.randomUUID());
        PatientPortalSession session = new PatientPortalSession();
        session.setId(UUID.randomUUID());
        session.setPortalAccountId(account.getId());
        session.setTokenHash("hash");
        session.setExpiresAt(Instant.now().minusSeconds(60));
        when(sessionRepository.findByTokenHash(anyString())).thenReturn(Optional.of(session));

        UnauthorizedException exception = assertThrows(UnauthorizedException.class,
                () -> service().requireSession("Bearer abc123"));

        assertEquals("PORTAL_SESSION_EXPIRED", exception.getCode());
        verify(sessionRepository, never()).save(session);
    }

    @Test
    void logoutRevokesActiveSession() {
        PatientPortalAccount account = account(UUID.randomUUID());
        PatientPortalSession session = new PatientPortalSession();
        session.setPortalAccountId(account.getId());
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        session.setId(UUID.randomUUID());
        session.setTokenHash("hash");
        when(sessionRepository.findByTokenHash(anyString())).thenReturn(Optional.of(session));

        service().logout("Bearer abc123");

        assertNotNull(session.getRevokedAt());
        verify(sessionRepository).save(session);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }
}
