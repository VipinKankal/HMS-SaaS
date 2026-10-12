package com.hms.auth;

import com.hms.audit.LoginAuditService;
import com.hms.branch.Branch;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.security.JwtAccessTokenClaims;
import com.hms.common.security.JwtAccessTokenService;
import com.hms.organization.Organization;
import com.hms.user.RefreshToken;
import com.hms.user.RefreshTokenService;
import com.hms.user.User;
import com.hms.user.UserCredential;
import com.hms.user.UserRepository;
import com.hms.user.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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

    public AuthService(UserRepository userRepository,
                       UserService userService,
                       RefreshTokenService refreshTokenService,
                       LoginAuditService loginAuditService,
                       AccessContextService accessContextService,
                       JwtAccessTokenService jwtAccessTokenService,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.refreshTokenService = refreshTokenService;
        this.loginAuditService = loginAuditService;
        this.accessContextService = accessContextService;
        this.jwtAccessTokenService = jwtAccessTokenService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public AuthResponse login(LoginRequest request) {
        String email = UserService.normalizeEmail(request.email());
        // Email is organization scoped. Never select an arbitrary account when
        // multiple organizations use the same address.
        List<User> matches = request.organizationId() == null
                ? userRepository.findTop2ByEmailIgnoreCase(email)
                : userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId(email, request.organizationId());
        User user = matches.size() == 1 ? matches.get(0) : null;
        if (user == null) {
            loginAuditService.record(null, null, email, "LOGIN", false, "INVALID_CREDENTIALS");
            throw invalidCredentials();
        }
        if (!STATUS_ACTIVE.equals(user.getStatus())) {
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    "ACCOUNT_" + user.getStatus());
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is not active");
        }
        UserCredential credential = userService.credentialForUpdate(user.getId());
        if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(Instant.now())) {
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false, "ACCOUNT_LOCKED");
            throw new UnauthorizedException("AUTH_ACCOUNT_LOCKED", "Account is temporarily locked");
        }
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            boolean locked = userService.registerFailedLogin(credential);
            loginAuditService.record(user.getId(), user.getOrganizationId(), email, "LOGIN", false,
                    locked ? "ACCOUNT_LOCKED" : "INVALID_CREDENTIALS");
            throw invalidCredentials();
        }
        userService.registerSuccessfulLogin(user);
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
        RefreshTokenService.IssuedRefreshToken rotated = refreshTokenService.rotate(current);
        loginAuditService.record(user.getId(), user.getOrganizationId(), user.getEmail(), "REFRESH", true, null);
        return build(user, rotated.rawToken());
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

    private AuthResponse issue(User user) {
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        RefreshTokenService.IssuedRefreshToken issued = refreshTokenService.issue(user.getId());
        String accessToken = createAccessToken(user, context);
        return toResponse(user, context, accessToken, issued.rawToken());
    }

    private AuthResponse build(User user, String refreshToken) {
        AccessContextService.UserAccessContext context = accessContextService.resolve(user);
        String accessToken = createAccessToken(user, context);
        return toResponse(user, context, accessToken, refreshToken);
    }

    private String createAccessToken(User user, AccessContextService.UserAccessContext context) {
        JwtAccessTokenClaims claims = new JwtAccessTokenClaims(
                user.getId().toString(),
                user.getId().toString(),
                context.companyId() == null ? null : context.companyId().toString(),
                context.organization() == null ? null : context.organization().getId().toString(),
                context.branchId() == null ? null : context.branchId().toString(),
                new ArrayList<>(context.roles()),
                new ArrayList<>(context.permissions()),
                userService.credentialFor(user.getId()).getTokenVersion());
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
                JwtAccessTokenService.ACCESS_TOKEN_LIFETIME.getSeconds(),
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
