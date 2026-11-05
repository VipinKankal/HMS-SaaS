package com.hms.modules.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.request.ChangePasswordRequest;
import com.hms.modules.auth.dto.request.ForgotPasswordRequest;
import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.request.LogoutRequest;
import com.hms.modules.auth.dto.request.RefreshRequest;
import com.hms.modules.auth.dto.request.ResetPasswordRequest;
import com.hms.modules.auth.dto.response.AuthBranchSummary;
import com.hms.modules.auth.dto.response.AuthOrganizationSummary;
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.dto.response.AuthUserSummary;
import com.hms.modules.auth.dto.response.MfaRecoveryCodesResponse;
import com.hms.modules.auth.dto.response.MfaSetupResponse;
import com.hms.modules.auth.dto.response.SessionResponse;
import com.hms.modules.auth.exception.InvalidCredentialsException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.exception.LoginRateLimitedException;
import com.hms.common.ratelimit.RateLimitProperties;
import com.hms.common.ratelimit.RateLimiter;
import com.hms.security.JwtAccessTokenClaims;
import com.hms.security.JwtAccessTokenService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.entity.UserMfa;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.MfaService;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.user.service.RecoveryCodeService;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.modules.user.service.SessionManagementService;
import com.hms.modules.user.service.UserService;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;
/**
 * Authentication workflow: login, refresh rotation, logout and credential change.
 */
@Service
public class AuthService {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final UserRepository userRepository;
    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAuditService loginAuditService;
    private final AccessContextService accessContextService;
    private final JwtAccessTokenService jwtAccessTokenService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;
    private final SessionManagementService sessionManagementService;
    private final MfaService mfaService;
    private final RecoveryCodeService recoveryCodeService;
    private final SubscriptionActivationRequestService subscriptionActivationRequestService;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimitProperties;

    @Autowired
    public AuthService(UserRepository userRepository,
                       UserService userService,
                       RefreshTokenService refreshTokenService,
                       LoginAuditService loginAuditService,
                       AccessContextService accessContextService,
                       JwtAccessTokenService jwtAccessTokenService,
                       PasswordEncoder passwordEncoder,
                       PasswordResetService passwordResetService,
                       SessionManagementService sessionManagementService,
                       MfaService mfaService,
                       RecoveryCodeService recoveryCodeService,
                       SubscriptionActivationRequestService subscriptionActivationRequestService,
                       RateLimiter rateLimiter,
                       RateLimitProperties rateLimitProperties) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.refreshTokenService = refreshTokenService;
        this.loginAuditService = loginAuditService;
        this.accessContextService = accessContextService;
        this.jwtAccessTokenService = jwtAccessTokenService;
        this.passwordEncoder = passwordEncoder;
        this.passwordResetService = passwordResetService;
        this.sessionManagementService = sessionManagementService;
        this.mfaService = mfaService;
        this.recoveryCodeService = recoveryCodeService;
        this.subscriptionActivationRequestService = subscriptionActivationRequestService;
        this.rateLimiter = rateLimiter;
        this.rateLimitProperties = rateLimitProperties;
    }

    /** Compatibility constructor for focused auth service tests. */
    public AuthService(UserRepository userRepository,
                       UserService userService,
                       RefreshTokenService refreshTokenService,
                       LoginAuditService loginAuditService,
                       AccessContextService accessContextService,
                       JwtAccessTokenService jwtAccessTokenService,
                       PasswordEncoder passwordEncoder,
                       PasswordResetService passwordResetService,
                       SessionManagementService sessionManagementService,
                       MfaService mfaService,
                       RecoveryCodeService recoveryCodeService,
                       SubscriptionActivationRequestService subscriptionActivationRequestService) {
        this(userRepository, userService, refreshTokenService, loginAuditService, accessContextService,
                jwtAccessTokenService, passwordEncoder, passwordResetService, sessionManagementService,
                mfaService, recoveryCodeService, subscriptionActivationRequestService, null, null);
    }

    /** Compatibility constructor for focused auth service tests. */
    public AuthService(UserRepository userRepository,
                       UserService userService,
                       RefreshTokenService refreshTokenService,
                       LoginAuditService loginAuditService,
                       AccessContextService accessContextService,
                       JwtAccessTokenService jwtAccessTokenService,
                       PasswordEncoder passwordEncoder,
                       PasswordResetService passwordResetService,
                       SessionManagementService sessionManagementService,
                       MfaService mfaService,
                       RecoveryCodeService recoveryCodeService) {
        this(userRepository, userService, refreshTokenService, loginAuditService, accessContextService,
                jwtAccessTokenService, passwordEncoder, passwordResetService, sessionManagementService,
                mfaService, recoveryCodeService, null, null, null);
    }

    @Transactional(noRollbackFor = {InvalidCredentialsException.class, UnauthorizedException.class})
    public AuthResponse login(LoginRequest request) {
        return login(request, null);
    }
    @Transactional(noRollbackFor = {InvalidCredentialsException.class, UnauthorizedException.class})
    public AuthResponse login(LoginRequest request, UUID trustedOrganizationId) {
        if (trustedOrganizationId != null && request.organizationId() != null && !trustedOrganizationId.equals(request.organizationId())) {
            throw new UnauthorizedException("AUTH_TENANT_MISMATCH", "This login URL belongs to another hospital");
        }
        String email = UserService.normalizeEmail(request.email());
        if (rateLimiter != null && rateLimitProperties != null) {
            String organizationKey = trustedOrganizationId == null
                    ? String.valueOf(request.organizationId())
                    : trustedOrganizationId.toString();
            var result = rateLimiter.tryAcquire(
                    "login-account|" + organizationKey + "|" + email,
                    rateLimitProperties.getAccountLoginLimit(),
                    rateLimitProperties.getAccountLoginWindowSeconds());
            if (!result.allowed()) {
                throw new LoginRateLimitedException(result.retryAfterSeconds());
            }
        }
        // Email is organization scoped. Never select an arbitrary account when
        // multiple organizations use the same address.
        UUID organizationId = trustedOrganizationId == null ? request.organizationId() : trustedOrganizationId;
        List<User> matches = organizationId == null
                ? userRepository.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(email)
                : userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId(email, organizationId);
        if (matches.isEmpty() && organizationId == null) {
            matches = userRepository.findTop2ByEmailIgnoreCase(email);
        }
        User user = matches.size() == 1 ? matches.get(0) : null;
        if (user == null) {
            loginAuditService.record(null, null, email, "LOGIN", false, "INVALID_CREDENTIALS");
            throw invalidCredentials();
        }
        AccessContextService.UserAccessContext accessContext = accessContextService.resolve(user);
        Set<String> userRoles = accessContext.roles();
        boolean isSuperAdmin = userRoles.contains("SUPER_ADMIN");
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    "ACCOUNT_" + user.getStatus());
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }
        String accountStatus = user.getAccountStatus();
        if (accountStatus != null && !STATUS_ACTIVE.equals(accountStatus)) {
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    "ACCOUNT_" + accountStatus);
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }
        UserCredential credential = userService.credentialForUpdate(user.getId());
        if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(Instant.now())) {
            if (isSuperAdmin) {
                long retryAfter = Math.max(1, java.time.Duration.between(Instant.now(), credential.getLockedUntil()).toSeconds());
                loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                        "SUPER_ADMIN_RESTRICTION_REJECTED");
                throw new LoginRateLimitedException(retryAfter);
            }
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false, "ACCOUNT_LOCKED");
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is temporarily locked");
        }
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            boolean locked = userService.registerFailedLogin(credential);
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    locked ? "ACCOUNT_LOCKED" : "INVALID_CREDENTIALS");
            if (isSuperAdmin && locked) {
                loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                        "SUPER_ADMIN_RESTRICTION_ACTIVATED");
            }
            throw invalidCredentials();
        }

        // Resolve user's roles to check for privileged roles requiring MFA
        // Check if user has a privileged role that requires MFA
        boolean isPrivilegedRole = mfaService.isPrivilegedRole(userRoles);
        boolean mfaEnabled = mfaService.requiredFor(user.getId());

        // Enforce MFA for privileged roles
        if (isPrivilegedRole) {
            if (!mfaEnabled) {
                loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false, "MFA_ENROLLMENT_REQUIRED");
                throw new UnauthorizedException("AUTH_MFA_ENROLLMENT_REQUIRED",
                        "Multi-factor authentication enrollment is required for privileged roles");
            }
        }

        // Require MFA challenge if MFA is enabled (either by privilege or opt-in)
        if (mfaEnabled || isPrivilegedRole) {
            String code = request.mfaCode();
            if (code == null || code.isBlank()) {
                loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false, "MFA_REQUIRED");
                throw new UnauthorizedException("AUTH_MFA_REQUIRED", "Multi-factor authentication code is required");
            }
            try {
                mfaService.verifyLogin(user.getId(), code);
            } catch (UnauthorizedException mfaFailure) {
                // Failed MFA challenges count toward the same lockout threshold as
                // failed passwords, preventing unlimited code guessing (BUG-005).
                userService.registerFailedLogin(credential);
                throw mfaFailure;
            }
        }
        // credentialForUpdate holds the per-user credential lock until this login
        // transaction completes. Refresh the user row after obtaining it so a
        // concurrent login cannot reuse a stale pre-lock lastLoginAt value.
        userService.refreshLoginState(user);
        boolean firstSuccessfulAdminLogin = user.getLastLoginAt() == null && userRoles.contains("HOSPITAL_ADMIN");
        userService.registerSuccessfulLogin(user);
        if (userRoles.contains("HOSPITAL_OWNER") && subscriptionActivationRequestService != null) {
            subscriptionActivationRequestService.ensureProvisionedAdminInviteNotifications(
                    user.getId(), user.getOrganizationId());
        }
        if (userRoles.contains("HOSPITAL_ADMIN") && subscriptionActivationRequestService != null) {
            if (firstSuccessfulAdminLogin) {
                subscriptionActivationRequestService.activateProvisionedSubscriptionsForFirstAdminLogin(
                        user.getId(), user.getOrganizationId());
            }
            subscriptionActivationRequestService.requestForHospitalAdminLogin(user.getId(), user.getOrganizationId());
        }
        AuthResponse response = issue(user);
        loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", true, null);
        return response;
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        RefreshToken current = refreshTokenService.requireActive(request.refreshToken());
        User user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid"));
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }
        
        // Check if user has a privileged role requiring MFA
        AccessContextService.UserAccessContext accessContext = accessContextService.resolve(user);
        Set<String> userRoles = accessContext.roles();
        boolean isPrivilegedRole = mfaService.isPrivilegedRole(userRoles);
        boolean mfaEnabled = mfaService.requiredFor(user.getId());
        
        // Prevent refresh token bypass for privileged users without MFA enrollment
        if (isPrivilegedRole && !mfaEnabled) {
            throw new UnauthorizedException("AUTH_MFA_ENROLLMENT_REQUIRED",
                    "Multi-factor authentication enrollment is required for privileged roles");
        }
        
        // For privileged users with MFA enabled, verify the MFA challenge was completed
        // (the verifyLogin call during login already ensured this, but we double-check
        // that the user's MFA is in an enabled state)
        if (isPrivilegedRole && mfaEnabled) {
            UserMfa userMfa = mfaService.requireRecord(user.getId());
            if (!Boolean.TRUE.equals(userMfa.getEnabled())) {
                throw new UnauthorizedException("AUTH_MFA_ENROLLMENT_REQUIRED",
                        "Multi-factor authentication must be enabled for privileged roles");
            }
        }
        
        RefreshTokenService.IssuedRefreshToken rotated = refreshTokenService.rotate(current);
        loginAuditService.record(user.getId(), user.getOrganizationId(), user.getEmail(), "REFRESH", true, null);
        return build(user, rotated.rawToken(), rotated.sessionId());
    }

    @Transactional
    public void logout(UUID userId, LogoutRequest request) {
        RefreshToken token = refreshTokenService.requireActive(request.refreshToken());
        if (!userId.equals(token.getUserId())) throw invalidCredentials();
        refreshTokenService.revokeAll(userId);
        userService.revokeAccessTokens(userId);
        loginAuditService.record(userId, null, null, "LOGOUT", true, null);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userService.require(userId);
        userService.changePassword(user, request.currentPassword(), request.newPassword());
        refreshTokenService.revokeAll(userId);
        loginAuditService.record(userId, user.getOrganizationId(), user.getEmail(),
                "CHANGE_PASSWORD", true, null);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.organizationId(), request.email());
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> sessions(UUID userId) {
        return sessionManagementService.listSessions(userId);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> sessions(UUID userId, UUID currentSessionId) {
        return sessionManagementService.listSessions(userId, currentSessionId);
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        sessionManagementService.revokeSession(userId, sessionId);
    }

    @Transactional
    public void logoutAll(UUID userId) {
        sessionManagementService.logoutAll(userId);
    }

    @Transactional
    public MfaSetupResponse setupMfa(UUID userId) {
        User user = userService.require(userId);
        return mfaService.setup(userId, user.getEmail());
    }

    @Transactional
    public void enableMfa(UUID userId, String code) {
        mfaService.enable(userId, code);
    }

    @Transactional
    public void disableMfa(UUID userId, String code) {
        mfaService.disable(userId, code);
    }

    @Transactional
    public MfaRecoveryCodesResponse generateRecoveryCodes(UUID userId) {
        List<String> codes = recoveryCodeService.generateRecoveryCodes(userId);
        return new MfaRecoveryCodesResponse(codes);
    }

    private AuthResponse issue(User user) {
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        RefreshTokenService.IssuedRefreshToken issued = context.roles().contains("SUPER_ADMIN")
                ? refreshTokenService.issueSuperAdmin(user.getId())
                : refreshTokenService.issue(user.getId());
        String accessToken = createAccessToken(user, context, issued.sessionId());
        return toResponse(user, context, accessToken, issued.rawToken());
    }

    private AuthResponse build(User user, String refreshToken, UUID sessionId) {
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        String accessToken = createAccessToken(user, context, sessionId);
        return toResponse(user, context, accessToken, refreshToken);
    }

    private String createAccessToken(User user, AccessContextService.UserAccessContext context, UUID sessionId) {
        JwtAccessTokenClaims claims = new JwtAccessTokenClaims(
                user.getId().toString(),
                user.getId().toString(),
                context.companyId() == null ? null : context.companyId().toString(),
                context.organization() == null ? null : context.organization().getId().toString(),
                context.branchId() == null ? null : context.branchId().toString(),
                new ArrayList<>(context.roles()),
                new ArrayList<>(context.permissions()),
                userService.credentialFor(user.getId()).getTokenVersion(),
                sessionId == null ? null : sessionId.toString());
        return jwtAccessTokenService.createAccessToken(claims);
    }

    private AuthResponse toResponse(User user,
                                    AccessContextService.UserAccessContext context,
                                    String accessToken,
                                    String refreshToken) {
        Organization organization = context.organization();
        AuthOrganizationSummary organizationSummary = organization == null ? null
                : new AuthOrganizationSummary(organization.getId(), organization.getName(), organization.getCode());
        List<AuthBranchSummary> branches = context.branches().stream()
                .map(branch -> new AuthBranchSummary(branch.getId(), branch.getName(), branch.getCode()))
                .toList();
        AuthUserSummary userSummary = new AuthUserSummary(user.getId(), user.getEmail(),
                user.getFirstName(), user.getLastName(), user.getOrganizationId());
        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtAccessTokenService.accessTokenLifetime().getSeconds(),
                userSummary,
                organizationSummary,
                branches,
                new ArrayList<>(context.roles()),
                new ArrayList<>(context.permissions()),
                new ArrayList<>(context.features()));
    }

    private static UnauthorizedException invalidCredentials() {
        return new InvalidCredentialsException();
    }
}
