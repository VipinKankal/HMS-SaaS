package com.hms.modules.user.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.PasswordBreachService;
import com.hms.security.PasswordPolicy;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
/**
 * Internal user lifecycle: creation, credentials and password changes.
 */
@Service
public class UserService {

    @PersistenceContext
    private EntityManager entityManager;

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final java.time.Duration LOCK_DURATION = java.time.Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final UserCredentialRepository credentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final PasswordBreachService passwordBreachService;

    public UserService(UserRepository userRepository,
                       UserCredentialRepository credentialRepository,
                       PasswordEncoder passwordEncoder,
                       PasswordPolicy passwordPolicy,
                       PasswordBreachService passwordBreachService) {
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.passwordBreachService = passwordBreachService;
    }

    @Transactional
    public User createUser(UUID organizationId,
                           String firstName,
                           String middleName,
                           String lastName,
                           String email,
                           String phone,
                           String employeeCode,
                           String status,
                           String rawPassword,
                           boolean mustChangePassword) {
        passwordPolicy.validate(rawPassword);
        String normalizedEmail = normalizeEmail(email);
        if (userRepository.existsByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId)) {
            throw new ConflictException("USER_EMAIL_EXISTS", "A user with this email already exists");
        }
        Instant now = Instant.now();
        User user = new User();
        user.setOrganizationId(organizationId);
        user.setFirstName(firstName);
        user.setMiddleName(middleName);
        user.setLastName(lastName);
        user.setEmail(normalizedEmail);
        user.setPhone(phone);
        user.setEmployeeCode(employeeCode);
        user.setStatus(status == null ? "ACTIVE" : status);
        user.setAccountStatus("ACTIVE");
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        User saved = userRepository.save(user);
        saveNewCredential(saved.getId(), rawPassword, mustChangePassword);
        return saved;
    }

    /**
     * Creates a staff account in {@code PENDING_ACTIVATION} state with no credential yet. The
     * credential is created when the invited staff member accepts and sets their initial password,
     * so an administrator never learns or sets the staff password.
     */
    @Transactional
    public User createPendingStaffUser(UUID organizationId,
                                       String firstName,
                                       String middleName,
                                       String lastName,
                                       String email,
                                       String phone,
                                       String employeeCode) {
        String normalizedEmail = normalizeEmail(email);
        if (userRepository.existsByEmailIgnoreCaseAndOrganizationId(normalizedEmail, organizationId)) {
            throw new ConflictException("USER_EMAIL_EXISTS", "A user with this email already exists");
        }
        Instant now = Instant.now();
        User user = new User();
        user.setOrganizationId(organizationId);
        user.setFirstName(firstName);
        user.setMiddleName(middleName);
        user.setLastName(lastName);
        user.setEmail(normalizedEmail);
        user.setPhone(phone);
        user.setEmployeeCode(employeeCode);
        user.setStatus("ACTIVE");
        user.setAccountStatus("PENDING_ACTIVATION");
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return userRepository.save(user);
    }

    /** Creates the deployment-level operator account; never expose this through a public API. */
    @Transactional
    public User createPlatformUser(String firstName, String lastName, String email, String rawPassword) {
        passwordPolicy.validate(rawPassword);
        String normalizedEmail = normalizeEmail(email);
        if (userRepository.findFirstByEmailIgnoreCaseAndOrganizationIdIsNull(normalizedEmail).isPresent()) {
            throw new ConflictException("PLATFORM_USER_EMAIL_EXISTS", "A platform user with this email already exists");
        }
        Instant now = Instant.now();
        User user = new User();
        user.setOrganizationId(null);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(normalizedEmail);
        user.setStatus("ACTIVE");
        user.setAccountStatus("ACTIVE");
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        User saved = userRepository.save(user);
        saveNewCredential(saved.getId(), rawPassword, true);
        return saved;
    }

    @Transactional
    public void setPassword(UUID userId, String rawPassword, boolean mustChangePassword) {
        passwordPolicy.validate(rawPassword);
        UserCredential credential = credentialRepository.findByUserIdForUpdate(userId).orElse(null);
        Instant now = Instant.now();
        if (credential == null) {
            saveNewCredential(userId, rawPassword, mustChangePassword);
            return;
        }
        credential.setPasswordHash(passwordEncoder.encode(rawPassword));
        credential.setTokenVersion(credential.getTokenVersion() + 1);
        credential.setPasswordChangedAt(now);
        credential.setUpdatedAt(now);
        credential.setMustChangePassword(mustChangePassword);
        credential.setFailedAttempts(0);
        credential.setLockedUntil(null);
        credentialRepository.save(credential);
    }

    @Transactional
    public void changePassword(User user, String currentPassword, String newPassword) {
        passwordPolicy.validate(newPassword);
        if (passwordBreachService.isBreached(newPassword)) {
            throw new BusinessValidationException("PASSWORD_BREACHED",
                    "This password has appeared in a known data breach. Please choose a different password.");
        }
        UserCredential credential = credentialRepository.findByUserIdForUpdate(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("USER_CREDENTIAL_NOT_FOUND",
                        "No credentials exist for this user"));
        if (!passwordEncoder.matches(currentPassword, credential.getPasswordHash())) {
            throw new UnauthorizedException("AUTH_INVALID_CREDENTIALS", "Current password is incorrect");
        }
        if (currentPassword.equals(newPassword)) {
            throw new BusinessValidationException("PASSWORD_UNCHANGED",
                    "New password must differ from the current password");
        }
        Instant now = Instant.now();
        credential.setPasswordHash(passwordEncoder.encode(newPassword));
        credential.setTokenVersion(credential.getTokenVersion() + 1);
        credential.setPasswordChangedAt(now);
        credential.setUpdatedAt(now);
        credential.setMustChangePassword(false);
        credentialRepository.save(credential);
    }

    @Transactional
    public void registerSuccessfulLogin(User user) {
        Instant now = Instant.now();
        user.setLastLoginAt(now);
        user.setUpdatedAt(now);
        userRepository.save(user);
        credentialRepository.findByUserId(user.getId()).ifPresent(credential -> {
            credential.setFailedAttempts(0);
            credential.setLockedUntil(null);
            credential.setUpdatedAt(now);
            credentialRepository.save(credential);
        });
    }

    /**
     * Refreshes the authenticated user after the credential row lock is acquired.
     * Concurrent login attempts can have loaded a stale lastLoginAt before waiting
     * on that lock; refreshing makes first-login decisions use the committed value.
     */
    @Transactional
    public void refreshLoginState(User user) {
        entityManager.refresh(user);
    }

    @Transactional
    public boolean registerFailedLogin(UserCredential credential) {
        credential = credentialRepository.findByUserIdForUpdate(credential.getUserId())
                .orElseThrow(() -> new UnauthorizedException("AUTH_INVALID_CREDENTIALS", "Invalid email or password"));
        if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(Instant.now())) return true;
        int attempts = credential.getFailedAttempts() == null ? 0 : credential.getFailedAttempts();
        attempts += 1;
        Instant now = Instant.now();
        credential.setFailedAttempts(attempts);
        credential.setUpdatedAt(now);
        boolean locked = attempts >= MAX_FAILED_ATTEMPTS;
        if (locked) {
            credential.setLockedUntil(now.plus(LOCK_DURATION));
            credential.setFailedAttempts(0);
        }
        credentialRepository.save(credential);
        return locked;
    }

    @Transactional(readOnly = true)
    public User require(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }

    @Transactional(readOnly = true)
    public UserCredential credentialFor(UUID userId) {
        return credentialRepository.findByUserId(userId).orElseThrow(() ->
                new UnauthorizedException("AUTH_INVALID_CREDENTIALS", "Invalid email or password"));
    }

    @Transactional
    public UserCredential credentialForUpdate(UUID userId) {
        return credentialRepository.findByUserIdForUpdate(userId).orElseThrow(() ->
                new UnauthorizedException("AUTH_INVALID_CREDENTIALS", "Invalid email or password"));
    }

    @Transactional
    public void revokeAccessTokens(UUID userId) {        UserCredential credential = credentialRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new UnauthorizedException("AUTH_INVALID_CREDENTIALS", "Account access is unavailable"));
        credential.setTokenVersion(credential.getTokenVersion() + 1);
        credential.setUpdatedAt(Instant.now());
        credentialRepository.save(credential);
    }

    public PasswordEncoder passwordEncoder() {
        return passwordEncoder;
    }

    @Transactional
    public void unlockAccount(UUID userId) {
        UserCredential credential = credentialRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_CREDENTIAL_NOT_FOUND",
                        "No credentials exist for this user"));
        credential.setFailedAttempts(0);
        credential.setLockedUntil(null);
        credential.setUpdatedAt(Instant.now());
        credentialRepository.save(credential);
    }

    /** Transitions the authentication lifecycle state of an account. */
    @Transactional
    public void setAccountStatus(UUID userId, String accountStatus) {
        User user = userRepository.findByIdForUpdate(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        user.setAccountStatus(accountStatus);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    /** Sets the initial staff password and activates the account (invitation acceptance). */
    @Transactional
    public void activateAccountWithPassword(UUID userId, String rawPassword) {
        setPassword(userId, rawPassword, false);
        User user = userRepository.findById(userId).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        user.setAccountStatus("ACTIVE");
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    private void saveNewCredential(UUID userId, String rawPassword, boolean mustChangePassword) {
        Instant now = Instant.now();
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setPasswordHash(passwordEncoder.encode(rawPassword));
        credential.setFailedAttempts(0);
        credential.setPasswordChangedAt(now);
        credential.setMustChangePassword(mustChangePassword);
        credential.setCreatedAt(now);
        credential.setUpdatedAt(now);
        credentialRepository.save(credential);
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
