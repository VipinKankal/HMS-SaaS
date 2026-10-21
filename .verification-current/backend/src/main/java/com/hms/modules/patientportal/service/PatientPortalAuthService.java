package com.hms.modules.patientportal.service;


import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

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
/**
 * Portal identity. Portal accounts are deliberately separate from staff users:
 * they resolve to a patient, authenticate against their own credential table,
 * and carry their own opaque sessions.
 */
@Service
public class PatientPortalAuthService {

    private static final String MODULE = "PORTAL";
    private static final String BEARER_PREFIX = "Bearer ";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PatientPortalAccountRepository accountRepository;
    private final PatientPortalCredentialRepository credentialRepository;
    private final PatientPortalSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final PatientPortalProperties properties;
    private final AuditService auditService;

    public PatientPortalAuthService(PatientPortalAccountRepository accountRepository,
                                    PatientPortalCredentialRepository credentialRepository,
                                    PatientPortalSessionRepository sessionRepository,
                                    PasswordEncoder passwordEncoder,
                                    PatientPortalProperties properties,
                                    AuditService auditService) {
        this.accountRepository = accountRepository;
        this.credentialRepository = credentialRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.auditService = auditService;
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public PortalLoginResponse login(PatientPortalLoginRequest request) {
        requireEnabled();
        PatientPortalAccount account = findAccount(request.identifier());
        if (account == null) {
            throw new UnauthorizedException("PORTAL_LOGIN_INVALID", "Invalid portal credentials");
        }
        if (!"ACTIVE".equals(account.getStatus())) {
            throw new UnauthorizedException("PORTAL_ACCOUNT_INACTIVE", "Portal account is not active");
        }
        PatientPortalCredential credential = credentialRepository.findForUpdateByPortalAccountId(account.getId())
                .orElseThrow(() -> new UnauthorizedException("PORTAL_LOGIN_INVALID", "Invalid portal credentials"));
        if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(Instant.now())) {
            throw new UnauthorizedException("PORTAL_ACCOUNT_LOCKED", "Portal account is temporarily locked");
        }
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            handleFailedAttempt(credential);
            throw new UnauthorizedException("PORTAL_LOGIN_INVALID", "Invalid portal credentials");
        }

        credential.setFailedAttempts(0);
        credential.setLockedUntil(null);
        credential.setUpdatedAt(Instant.now());
        credentialRepository.save(credential);

        account.setLastLoginAt(Instant.now());
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);

        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getSessionTtlSeconds());
        String token = issueToken();
        PatientPortalSession session = new PatientPortalSession();
        session.setId(UUID.randomUUID());
        session.setPortalAccountId(account.getId());
        session.setTokenHash(hash(token));
        session.setExpiresAt(expiresAt);
        session.setCreatedAt(now);
        session.setLastUsedAt(now);
        sessionRepository.save(session);

        auditService.record(AuditService.AuditEntry.of(MODULE, "PORTAL_LOGIN", "PORTAL_SESSION", session.getId())
                .withOrganization(account.getOrganizationId())
                .withPatient(account.getPatientId())
                .withSnapshot(null, java.util.Map.of("accountId", account.getId().toString(), "expiresAt", expiresAt.toString())));

        return new PortalLoginResponse(token, expiresAt, account.getId(), account.getPatientId());
    }

    @Transactional
    public PortalSession requireSession(String authorizationHeader) {
        requireEnabled();
        String token = normalizeBearer(authorizationHeader);
        PatientPortalSession session = sessionRepository.findByTokenHash(hash(token))
                .orElseThrow(() -> new UnauthorizedException("PORTAL_SESSION_INVALID", "Portal session is invalid"));
        if (session.getRevokedAt() != null || session.getExpiresAt() == null
                || !session.getExpiresAt().isAfter(Instant.now())) {
            throw new UnauthorizedException("PORTAL_SESSION_EXPIRED", "Portal session has expired");
        }
        PatientPortalAccount account = accountRepository.findById(session.getPortalAccountId())
                .orElseThrow(() -> new UnauthorizedException("PORTAL_SESSION_INVALID", "Portal session is invalid"));
        if (!"ACTIVE".equals(account.getStatus())) {
            throw new UnauthorizedException("PORTAL_ACCOUNT_INACTIVE", "Portal account is not active");
        }
        if (!accountRepository.patientBelongsToOrganization(account.getPatientId(), account.getOrganizationId())) {
            throw new UnauthorizedException("PORTAL_SESSION_INVALID", "Portal session is invalid");
        }
        session.setLastUsedAt(Instant.now());
        sessionRepository.save(session);
        return new PortalSession(token, account.getId(), account.getPatientId(), account.getOrganizationId());
    }

    @Transactional
    public void logout(String authorizationHeader) {
        String token = normalizeBearer(authorizationHeader);
        sessionRepository.findByTokenHash(hash(token)).ifPresent(session -> {
            session.setRevokedAt(Instant.now());
            sessionRepository.save(session);
            accountRepository.findById(session.getPortalAccountId()).ifPresent(account ->
                    auditService.record(AuditService.AuditEntry.of(MODULE, "PORTAL_LOGOUT", "PORTAL_SESSION", session.getId())
                            .withOrganization(account.getOrganizationId()).withPatient(account.getPatientId())));
        });
    }

    private PatientPortalAccount findAccount(String identifier) {
        String value = identifier == null ? "" : identifier.trim();
        if (value.contains("@")) {
            return accountRepository.findByEmailIgnoreCase(value.toLowerCase(Locale.ROOT)).orElse(null);
        }
        return accountRepository.findByPhone(value).orElse(null);
    }

    private void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new UnauthorizedException("PORTAL_DISABLED", "Patient portal is disabled");
        }
    }

    private void handleFailedAttempt(PatientPortalCredential credential) {
        int attempts = credential.getFailedAttempts() == null ? 0 : credential.getFailedAttempts();
        attempts++;
        credential.setFailedAttempts(attempts);
        if (attempts >= properties.getMaxFailedAttempts()) {
            credential.setLockedUntil(Instant.now().plusSeconds(properties.getLockDurationMinutes() * 60));
        }
        credential.setUpdatedAt(Instant.now());
        credentialRepository.save(credential);
    }

    private static String normalizeBearer(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw new UnauthorizedException("PORTAL_SESSION_REQUIRED", "Portal session is required");
        }
        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw new UnauthorizedException("PORTAL_SESSION_REQUIRED", "Portal session is required");
        }
        return token;
    }

    private static String issueToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
