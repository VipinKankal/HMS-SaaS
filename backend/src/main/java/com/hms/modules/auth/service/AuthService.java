package com.hms.modules.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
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
import com.hms.modules.auth.dto.response.AuthResponse;
import com.hms.modules.auth.dto.response.AuthOrganizationSummary;
import com.hms.modules.auth.dto.response.AuthBranchSummary;
import com.hms.modules.auth.dto.response.AuthUserSummary;
import com.hms.modules.auth.dto.response.SessionResponse;
import com.hms.modules.auth.exception.InvalidCredentialsException;
import com.hms.common.exception.LoginRateLimitedException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.ratelimit.RateLimitProperties;
import com.hms.common.ratelimit.RateLimiter;
import com.hms.security.JwtAccessTokenClaims;
import com.hms.security.JwtAccessTokenService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.modules.user.service.SessionManagementService;
import com.hms.modules.user.service.UserService;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;

/**
 * Authentication workflow: login, refresh rotation, logout and credential
 * change.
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
    private final SubscriptionActivationRequestService subscriptionActivationRequestService;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimitProperties;
    private final UserBranchRepository userBranchRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TenantHostResolver tenantHostResolver;
    private static final int MAX_CONCURRENT_SESSIONS = 5;

    public AuthService(UserRepository userRepository,
            UserService userService,
            RefreshTokenService refreshTokenService,
            LoginAuditService loginAuditService,
            AccessContextService accessContextService,
            JwtAccessTokenService jwtAccessTokenService,
            PasswordEncoder passwordEncoder,
            PasswordResetService passwordResetService,
            SessionManagementService sessionManagementService,
            SubscriptionActivationRequestService subscriptionActivationRequestService,
            UserBranchRepository userBranchRepository,
            RateLimiter rateLimiter,
            RateLimitProperties rateLimitProperties,
            RefreshTokenRepository refreshTokenRepository,
            TenantHostResolver tenantHostResolver) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.refreshTokenService = refreshTokenService;
        this.loginAuditService = loginAuditService;
        this.accessContextService = accessContextService;
        this.jwtAccessTokenService = jwtAccessTokenService;
        this.passwordEncoder = passwordEncoder;
        this.passwordResetService = passwordResetService;
        this.sessionManagementService = sessionManagementService;
        this.subscriptionActivationRequestService = subscriptionActivationRequestService;
        this.userBranchRepository = userBranchRepository;
        this.rateLimiter = rateLimiter;
        this.rateLimitProperties = rateLimitProperties;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tenantHostResolver = tenantHostResolver;
    }

    @Transactional(noRollbackFor = { InvalidCredentialsException.class, LoginRateLimitedException.class,
            UnauthorizedException.class })
    public AuthResponse login(LoginRequest request) {
        return login(request, null, null, null);
    }

    @Transactional(noRollbackFor = { InvalidCredentialsException.class, LoginRateLimitedException.class,
            UnauthorizedException.class })
    public AuthResponse login(LoginRequest request, UUID trustedOrganizationId) {
        return login(request, trustedOrganizationId, null, null);
    }

    @Transactional(noRollbackFor = { InvalidCredentialsException.class, LoginRateLimitedException.class,
            UnauthorizedException.class })
    public AuthResponse login(LoginRequest request, UUID trustedOrganizationId, String ipAddress, String userAgent) {
        return loginInternal(request, trustedOrganizationId, ipAddress, userAgent, false, false);
    }

    @Transactional(noRollbackFor = { InvalidCredentialsException.class, LoginRateLimitedException.class,
            UnauthorizedException.class })
    public AuthResponse loginHospitalV2(LoginRequest request, UUID trustedOrganizationId, String requestHost,
            String ipAddress, String userAgent) {
        if (trustedOrganizationId == null || requestHost == null || requestHost.isBlank()
                || tenantHostResolver == null) {
            throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "This hospital login URL is unavailable");
        }
        TenantHostResolver.HostResolution host = tenantHostResolver.classify(requestHost);
        if (host.type() != TenantHostResolver.HostType.TENANT
                || !trustedOrganizationId.equals(host.organizationId())) {
            throw new UnauthorizedException("AUTH_TENANT_HOST_INVALID", "This hospital login URL is unavailable");
        }
        return loginInternal(request, trustedOrganizationId, ipAddress, userAgent, false, true);
    }

    /**
     * Authenticates only a platform-scoped Super Admin; never selects a hospital
     * from client input.
     */
    @Transactional(noRollbackFor = { InvalidCredentialsException.class, LoginRateLimitedException.class,
            UnauthorizedException.class })
    public AuthResponse loginPlatform(LoginRequest request, String ipAddress, String userAgent) {
        if (request.organizationId() != null) {
            throw new UnauthorizedException("AUTH_PLATFORM_LOGIN_SCOPE_INVALID",
                    "A platform login cannot select a hospital organization");
        }
        return loginInternal(request, null, ipAddress, userAgent, true, false);
    }

    private AuthResponse loginInternal(LoginRequest request, UUID trustedOrganizationId, String ipAddress,
            String userAgent, boolean platformOnly, boolean hospitalV2Protocol) {
        if (trustedOrganizationId != null && request.organizationId() != null
                && !trustedOrganizationId.equals(request.organizationId())) {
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
        UUID organizationId = platformOnly ? null
                : trustedOrganizationId == null ? request.organizationId() : trustedOrganizationId;
        List<User> matches = organizationId == null
                ? userRepository.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(email)
                : userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId(email, organizationId);
        if (matches.isEmpty() && organizationId == null && !platformOnly) {
            matches = userRepository.findTop2ByEmailIgnoreCase(email);
        }
        User matchedUser = matches.size() == 1 ? matches.get(0) : null;
        if (matchedUser == null) {
            loginAuditService.record(null, null, email, "LOGIN", false, "INVALID_CREDENTIALS");
            throw invalidCredentials();
        }
        final User user = userRepository.findByIdForUpdate(matchedUser.getId())
                .orElseThrow(AuthService::invalidCredentials);
        AccessContextService.UserAccessContext accessContext = accessContextService.resolve(user);
        Set<String> userRoles = accessContext.roles();
        boolean isSuperAdmin = userRoles.contains("SUPER_ADMIN");
        if (platformOnly && (!isSuperAdmin || user.getOrganizationId() != null)) {
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    "PLATFORM_SCOPE_REQUIRED");
            throw invalidCredentials();
        }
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
            long retryAfter = retryAfterSeconds(credential.getLockedUntil());
            if (isSuperAdmin) {
                loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                        "SUPER_ADMIN_RESTRICTION_REJECTED");
            } else {
                loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                        "ACCOUNT_LOCKED");
            }
            throw new LoginRateLimitedException(retryAfter);
        }
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            boolean locked = userService.registerFailedLogin(credential);
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    locked ? "ACCOUNT_LOCKED" : "INVALID_CREDENTIALS");
            if (locked) {
                if (isSuperAdmin) {
                    loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                            "SUPER_ADMIN_RESTRICTION_ACTIVATED");
                }
                throw new LoginRateLimitedException(retryAfterSeconds(credential.getLockedUntil()));
            }
            throw invalidCredentials();
        }

        // credentialForUpdate holds the per-user credential lock until this login
        // transaction completes. Refresh the user row after obtaining it so a
        // concurrent login cannot reuse a stale pre-lock lastLoginAt value.
        userService.refreshLoginState(user);
        boolean firstSuccessfulAdminLogin = user.getLastLoginAt() == null && userRoles.contains("HOSPITAL_ADMIN");
        if (firstSuccessfulAdminLogin && userBranchRepository != null) {
            for (UserBranch assignment : userBranchRepository.findByUserIdAndStatus(
                    user.getId(), "PENDING_ADMIN_ACTIVATION")) {
                assignment.setStatus(STATUS_ACTIVE);
                userBranchRepository.save(assignment);
            }
        }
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

        // SEC-051: Concurrent session control — limit active sessions per user
        List<RefreshToken> activeTokens = refreshTokenRepository.findByUserIdForUpdateOrderById(user.getId())
                .stream().filter(token -> token.getRevokedAt() == null).toList();
        final List<UUID> revokedSessionIds = new ArrayList<>();
        if (activeTokens.size() >= MAX_CONCURRENT_SESSIONS) {
            // Revoke oldest sessions to make room
            activeTokens.stream()
                    .sorted((a, b) -> {
                        Instant ta = a.getCreatedAt() != null ? a.getCreatedAt() : Instant.EPOCH;
                        Instant tb = b.getCreatedAt() != null ? b.getCreatedAt() : Instant.EPOCH;
                        return ta.compareTo(tb);
                    })
                    .limit(activeTokens.size() - MAX_CONCURRENT_SESSIONS + 1)
                    .forEach(token -> {
                        if (user.getOrganizationId() != null) {
                            if (refreshTokenService.revokeHospitalSessionCanonical(user.getId(), token.getId())) {
                                revokedSessionIds.add(token.getId());
                            }
                        } else {
                            token.setRevokedAt(Instant.now());
                            refreshTokenRepository.save(token);
                            revokedSessionIds.add(token.getId());
                        }
                    });
        }

        AuthResponse response = issue(user, revokedSessionIds, hospitalV2Protocol);
        loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", true, null);
        return response;
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        return refresh(request, null);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request, String requestHost) {
        RefreshToken current = refreshTokenService.requireActiveForRefresh(request.refreshToken());
        User user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid"));
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }

        requireRefreshHostMatches(user, requestHost);

        RefreshTokenService.IssuedRefreshToken rotated = refreshTokenService.rotate(current);
        loginAuditService.record(user.getId(), user.getOrganizationId(), user.getEmail(), "REFRESH", true, null);
        return build(user, rotated);
    }

    @Transactional
    public AuthResponse refreshHospital(RefreshRequest request, String requestHost, UUID sessionId) {
        RefreshToken current = refreshTokenService.requireActiveForHospitalRefresh(
                request.refreshToken(), sessionId);
        User user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID",
                        "Refresh token is invalid"));
        if (!STATUS_ACTIVE.equals(user.getStatus()) || user.getOrganizationId() == null) {
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
        }
        requireRefreshHostMatches(user, requestHost);

        RefreshTokenService.IssuedRefreshToken rotated = refreshTokenService.rotateHospitalInPlace(current);
        loginAuditService.record(user.getId(), user.getOrganizationId(), user.getEmail(), "REFRESH", true, null);
        return build(user, rotated);
    }

    @Transactional
    public AuthResponse recoverHospitalAccess(String rawRefreshToken, String requestHost, UUID sessionId) {
        RefreshToken current = refreshTokenService.requireActiveForHospitalRefresh(rawRefreshToken, sessionId);
        User user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID",
                        "Refresh token is invalid"));
        if (!STATUS_ACTIVE.equals(user.getStatus()) || user.getOrganizationId() == null) {
            throw new UnauthorizedException("AUTH_REFRESH_TOKEN_INVALID", "Refresh token is invalid");
        }
        requireRefreshHostMatches(user, requestHost);
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        String generation = RefreshTokenService.generationFingerprint(current.getTokenHash());
        String accessToken = createAccessToken(user, context, current.getId(), generation);
        return toResponse(user, context, accessToken, null, current.getId(), List.of());
    }

    private void requireRefreshHostMatches(User user, String requestHost) {
        if (tenantHostResolver == null || requestHost == null || requestHost.isBlank()) {
            throw invalidRefreshHost();
        }
        TenantHostResolver.HostResolution host = tenantHostResolver.classify(requestHost);
        if (host.type() == TenantHostResolver.HostType.TENANT && user.getOrganizationId() != null
                && user.getOrganizationId().equals(host.organizationId())) {
            return;
        }
        if (host.type() == TenantHostResolver.HostType.PLATFORM && user.getOrganizationId() == null
                && accessContextService.resolve(user).roles().contains("SUPER_ADMIN")) {
            return;
        }
        throw invalidRefreshHost();
    }

    private static UnauthorizedException invalidRefreshHost() {
        return new UnauthorizedException("AUTH_REFRESH_HOST_INVALID",
                "Refresh token is not valid for this hostname");
    }

    @Transactional
    public UUID logout(UUID userId, LogoutRequest request) {
        return logout(userId, request, null);
    }

    @Transactional
    public UUID logout(UUID authenticatedUserId, LogoutRequest request, String requestHost) {
        if (request == null || request.refreshToken() == null || request.refreshToken().isBlank()) {
            return null;
        }
        RefreshToken token = refreshTokenService.findForLogout(request.refreshToken()).orElse(null);
        if (token == null) {
            return null;
        }
        if (authenticatedUserId != null && !authenticatedUserId.equals(token.getUserId())) {
            throw invalidCredentials();
        }
        User user = userRepository.findById(token.getUserId()).orElse(null);
        if (user != null && requestHost != null && !requestHost.isBlank()) {
            requireRefreshHostMatches(user, requestHost);
        }
        if (user != null && user.getOrganizationId() != null) {
            refreshTokenService.revokeHospitalSessionCanonical(token.getUserId(), token.getId());
        } else {
            refreshTokenService.revoke(request.refreshToken());
        }
        loginAuditService.record(token.getUserId(), user == null ? null : user.getOrganizationId(),
                user == null ? null : user.getEmail(), "LOGOUT", true, null);
        return token.getId();
    }

    @Transactional
    public void logoutHospitalSession(UUID authenticatedUserId, UUID sessionId, String rawRefreshToken,
            String requestHost) {
        RefreshToken token = refreshTokenService.requireHospitalLogoutSession(sessionId, rawRefreshToken);
        if (authenticatedUserId != null && !authenticatedUserId.equals(token.getUserId())) {
            throw invalidCredentials();
        }
        User user = userRepository.findById(token.getUserId()).orElse(null);
        if (user == null || user.getOrganizationId() == null) {
            throw new UnauthorizedException("AUTH_REFRESH_HOST_INVALID",
                    "Refresh token is not valid for this hostname");
        }
        requireRefreshHostMatches(user, requestHost);
        if (token.getRevokedAt() == null) {
            refreshTokenService.revokeHospitalSessionCanonical(token.getUserId(), sessionId);
            loginAuditService.record(token.getUserId(), user.getOrganizationId(), user.getEmail(), "LOGOUT", true,
                    null);
        }
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(
                        () -> new UnauthorizedException("AUTH_INVALID_CREDENTIALS", "Account access is unavailable"));
        userService.changePassword(user, request.currentPassword(), request.newPassword());
        if (user.getOrganizationId() == null)
            refreshTokenService.revokeAll(userId);
        else
            refreshTokenService.revokeAllHospitalCanonical(userId);
        loginAuditService.record(userId, user.getOrganizationId(), user.getEmail(),
                "CHANGE_PASSWORD", true, null);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.organizationId(), request.email());
    }

    @Transactional
    public void requestHospitalPasswordOtp(UUID organizationId, String email) {
        passwordResetService.requestHospitalOtp(organizationId, email);
    }

    @Transactional(noRollbackFor = com.hms.common.exception.BusinessValidationException.class)
    public String verifyHospitalPasswordOtp(UUID organizationId, String email, String otp) {
        return passwordResetService.verifyHospitalOtp(organizationId, email, otp);
    }

    @Transactional(noRollbackFor = com.hms.common.exception.BusinessValidationException.class)
    public PasswordResetService.HospitalReauthResult verifyHospitalPasswordOtpForRecovery(
            UUID organizationId, String email, String otp, UUID authenticatedUserId, UUID sessionId) {
        return passwordResetService.verifyHospitalOtpForRecovery(
                organizationId, email, otp, authenticatedUserId, sessionId);
    }

    @Transactional
    public void resetHospitalPassword(UUID organizationId, ResetPasswordRequest request) {
        passwordResetService.resetHospitalPassword(organizationId, request);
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

    private AuthResponse issue(User user, List<UUID> revokedSessionIds, boolean hospitalV2Protocol) {
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        RefreshTokenService.IssuedRefreshToken issued = context.roles().contains("SUPER_ADMIN")
                ? refreshTokenService.issueSuperAdmin(user.getId())
                : hospitalV2Protocol && user.getOrganizationId() != null
                        ? refreshTokenService.issueHospitalV2(user.getId())
                        : refreshTokenService.issue(user.getId());
        String generation = user.getOrganizationId() == null ? null : issued.generationFingerprint();
        String accessToken = createAccessToken(user, context, issued.sessionId(), generation);
        return toResponse(user, context, accessToken, issued.rawToken(), issued.sessionId(), revokedSessionIds);
    }

    private AuthResponse build(User user, RefreshTokenService.IssuedRefreshToken issued) {
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        String generation = user.getOrganizationId() == null ? null : issued.generationFingerprint();
        String accessToken = createAccessToken(user, context, issued.sessionId(), generation);
        return toResponse(user, context, accessToken, issued.rawToken(), issued.sessionId(), List.of());
    }

    private String createAccessToken(User user, AccessContextService.UserAccessContext context,
            UUID sessionId, String refreshGeneration) {
        JwtAccessTokenClaims claims = new JwtAccessTokenClaims(
                user.getId().toString(),
                user.getId().toString(),
                context.organization() == null ? null : context.organization().getId().toString(),
                context.branchId() == null ? null : context.branchId().toString(),
                List.copyOf(context.roles()),
                List.copyOf(context.permissions()),
                userService.credentialFor(user.getId()).getTokenVersion(),
                sessionId == null ? null : sessionId.toString(),
                context.organization() == null ? null : com.hms.security.ProductCode.HMS,
                refreshGeneration);
        return jwtAccessTokenService.createAccessToken(claims);
    }

    private AuthResponse toResponse(User user,
            AccessContextService.UserAccessContext context,
            String accessToken,
            String refreshToken,
            UUID sessionId,
            List<UUID> revokedSessionIds) {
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
                new ArrayList<>(context.features()),
                sessionId,
                List.copyOf(revokedSessionIds),
                null,
                null);
    }

    private static long retryAfterSeconds(Instant lockedUntil) {
        if (lockedUntil == null)
            return 1;
        return Math.max(1, Duration.between(Instant.now(), lockedUntil).toSeconds());
    }

    private static UnauthorizedException invalidCredentials() {
        return new InvalidCredentialsException();
    }
}
