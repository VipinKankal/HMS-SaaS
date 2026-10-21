package com.hms.modules.user.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.response.MfaSetupResponse;
import com.hms.modules.auth.service.AccessContextService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.user.entity.UserMfa;
import com.hms.modules.user.repository.UserMfaRepository;
/**
 * TOTP multi-factor authentication (spec 74). Globally feature-gated ({@code hms.security.mfa.enabled},
 * default false) and opt-in per user. The shared secret is stored only AES-256-GCM encrypted, and
 * every operation fails closed when no encryption key is configured. Enrollment shows the secret
 * once; only codes, never secrets, are accepted afterwards.
 */
@Service
public class MfaService {

    private static final String METHOD_TOTP = "TOTP";

    private final UserMfaRepository repository;
    private final TotpService totpService;
    private final MfaEncryptionService encryptionService;
    private final LoginAuditService loginAuditService;
    private final boolean enabled;
    private final String issuer;
    private final Set<String> requiredRoles;
public MfaService(UserMfaRepository repository,
                        TotpService totpService,
                        MfaEncryptionService encryptionService,
                        LoginAuditService loginAuditService,
                        AccessContextService accessContextService,
                        RecoveryCodeService recoveryCodeService,
                        @Value("${hms.security.mfa.enabled:false}") boolean enabled,
                        @Value("${hms.security.mfa.issuer:HMS SaaS}") String issuer,
                        
@Value("${hms.security.mfa.required-roles:SUPER_ADMIN,COMPANY_ADMIN,HOSPITAL_OWNER,HOSPITAL_ADMIN}") List<String> 
requiredRoles) {
          this.repository = repository;
          this.totpService = totpService;
          this.encryptionService = encryptionService;
          this.loginAuditService = loginAuditService;
          this.recoveryCodeService = recoveryCodeService;
          this.enabled = enabled;
          this.issuer = issuer;
          this.requiredRoles = requiredRoles == null ? Set.of() : Set.copyOf(requiredRoles);
      }
private RecoveryCodeService recoveryCodeService;

    public boolean enabled() {
        return enabled;
    }

    @Transactional(readOnly = true)
    public boolean requiredFor(UUID userId) {
        return enabled && repository.existsByUserIdAndEnabledTrue(userId);
    }

    @Transactional(readOnly = true)
    public boolean isMfaRequiredForUser(UUID userId) {
        if (!enabled) {
            return false;
        }
        // Check if user has MFA enabled
        if (repository.existsByUserIdAndEnabledTrue(userId)) {
            return true;
        }
        // Check if user has a privileged role that requires MFA
        if (requiredRoles.isEmpty()) {
            return false;
        }
        // We need to check user's roles via AccessContextService
        // This requires a User object, so we'll need to fetch the user
        // For now, return false - the actual check will be done in AuthService
        return false;
    }

    /**
     * Checks if the given roles contain any privileged role that requires MFA.
     * Only returns true when MFA is globally enabled.
     */
    public boolean isPrivilegedRole(Set<String> roles) {
        if (!enabled || roles == null || roles.isEmpty() || requiredRoles.isEmpty()) {
            return false;
        }
        for (String role : roles) {
            if (requiredRoles.contains(role)) {
                return true;
            }
        }
        return false;
    }

    @Transactional
    public MfaSetupResponse setup(UUID userId, String accountName) {
        requireEnabled();
        repository.findByUserId(userId).ifPresent(existing -> {
            if (Boolean.TRUE.equals(existing.getEnabled())) {
                throw new ConflictException("MFA_ALREADY_ENABLED", "Multi-factor authentication is already enabled");
            }
        });
        String secret = totpService.generateSecret();
        Instant now = Instant.now();
        UserMfa record = repository.findByUserId(userId).orElseGet(UserMfa::new);
        record.setUserId(userId);
        record.setMethod(METHOD_TOTP);
        record.setSecretEncrypted(encryptionService.encrypt(secret));
        record.setEnabled(false);
        record.setConfirmedAt(null);
        record.setCreatedAt(record.getCreatedAt() == null ? now : record.getCreatedAt());
        record.setUpdatedAt(now);
        repository.save(record);
        return new MfaSetupResponse(secret, totpService.otpauthUri(issuer, accountName, secret));
    }

    @Transactional
    public void enable(UUID userId, String code) {
        requireEnabled();
        UserMfa record = requireRecord(userId);
        if (Boolean.TRUE.equals(record.getEnabled())) {
            throw new ConflictException("MFA_ALREADY_ENABLED", "Multi-factor authentication is already enabled");
        }
        if (!totpService.verify(encryptionService.decrypt(record.getSecretEncrypted()), code)) {
            throw invalidCode();
        }
        Instant now = Instant.now();
        record.setEnabled(true);
        record.setConfirmedAt(now);
        record.setLastVerifiedCounter(null); // Initialize replay protection
        record.setUpdatedAt(now);
        repository.save(record);
        loginAuditService.record(userId, null, null, "MFA_ENABLED", true, null);

        // Generate recovery codes
        recoveryCodeService.generateRecoveryCodes(userId);
    }

@Transactional
    public void disable(UUID userId, String code) {
        requireEnabled();
        UserMfa record = requireRecord(userId);
        if (!Boolean.TRUE.equals(record.getEnabled())
                || !totpService.verify(encryptionService.decrypt(record.getSecretEncrypted()), code)) {
            throw invalidCode();
        }
        recoveryCodeService.deleteRecoveryCodes(userId);
        repository.delete(record);
        loginAuditService.record(userId, null, null, "MFA_DISABLED", true, null);
    }

    @Transactional
    public List<String> generateRecoveryCodes(UUID userId) {
        requireEnabled();
        return recoveryCodeService.generateRecoveryCodes(userId);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public void verifyLogin(UUID userId, String code) {
        UserMfa record = repository.findByUserId(userId)
                .filter(existing -> Boolean.TRUE.equals(existing.getEnabled()))
                .orElseThrow(() -> new UnauthorizedException("AUTH_MFA_INVALID", "Multi-factor code is invalid"));

        // First, try to verify as a recovery code
        if (recoveryCodeService.verifyAndConsumeRecoveryCode(userId, code)) {
            loginAuditService.record(userId, null, null, "LOGIN", true, null);
            record.setLastUsedAt(Instant.now());
            record.setUpdatedAt(Instant.now());
            repository.save(record);
            return;
        }

        // Verify as TOTP with replay protection
        Long verifiedCounter = totpService.verifyAndGetCounter(encryptionService.decrypt(record.getSecretEncrypted()), code);
        if (verifiedCounter == null) {
            loginAuditService.record(userId, null, null, "LOGIN", false, "MFA_INVALID");
            throw new UnauthorizedException("AUTH_MFA_INVALID", "Multi-factor code is invalid");
        }

        // Check for replay attack
        Long lastVerifiedCounter = record.getLastVerifiedCounter();
        if (lastVerifiedCounter != null && verifiedCounter <= lastVerifiedCounter) {
            loginAuditService.record(userId, null, null, "LOGIN", false, "MFA_REPLAY");
            throw new UnauthorizedException("AUTH_MFA_REPLAY", "Multi-factor code has already been used");
        }

        // Update the last verified counter - optimistic locking via @Version
        // will handle concurrent request protection. If two requests verify the
        // same code concurrently, the second save will fail and the user must retry.
        record.setLastVerifiedCounter(verifiedCounter);
        record.setLastUsedAt(Instant.now());
        record.setUpdatedAt(Instant.now());
        repository.save(record);
        loginAuditService.record(userId, null, null, "LOGIN", true, null);
    }

    @Transactional
    public UserMfa requireRecord(UUID userId) {
        return repository.findByUserId(userId).orElseThrow(() ->
                new ResourceNotFoundException("MFA_NOT_ENROLLED", "Multi-factor authentication is not set up"));
    }

    private void requireEnabled() {
        if (!enabled) {
            throw new BusinessValidationException("MFA_DISABLED", "Multi-factor authentication is not enabled");
        }
        if (!encryptionService.configured()) {
            throw new ExternalServiceException("MFA_NOT_CONFIGURED",
                    "Multi-factor authentication is not configured");
        }
    }

    private static UnauthorizedException invalidCode() {
        return new UnauthorizedException("AUTH_MFA_INVALID", "Multi-factor code is invalid");
    }
}