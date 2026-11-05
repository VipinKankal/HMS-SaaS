package com.hms.modules.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.dto.request.RefreshRequest;
import com.hms.modules.auth.service.AccessContextService;
import com.hms.modules.auth.service.AuthService;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.exception.LoginRateLimitedException;
import com.hms.security.JwtAccessTokenService;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;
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

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private LoginAuditService loginAuditService;
    @Mock private AccessContextService accessContextService;
    @Mock private JwtAccessTokenService jwtAccessTokenService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PasswordResetService passwordResetService;
    @Mock private SessionManagementService sessionManagementService;
    @Mock private MfaService mfaService;
    @Mock private RecoveryCodeService recoveryCodeService;
    @Mock private SubscriptionActivationRequestService subscriptionActivationRequestService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, userService, refreshTokenService, loginAuditService,
                accessContextService, jwtAccessTokenService, passwordEncoder, passwordResetService,
                sessionManagementService, mfaService, recoveryCodeService, subscriptionActivationRequestService);
    }

    @Test
    void onlyFirstSuccessfulHospitalAdminLoginStartsProvisionedActivation() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setEmail("admin@example.test");
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setPasswordHash("hash");
        Set<String> roles = Set.of("HOSPITAL_ADMIN");
        AccessContextService.UserAccessContext context = new AccessContextService.UserAccessContext(
                user, null, null, null, roles, Set.of(), List.of(), Set.of());

        when(userRepository.findTop2ByEmailIgnoreCase("admin@example.test")).thenReturn(List.of(user));
        when(userService.credentialForUpdate(userId)).thenReturn(credential);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
        when(accessContextService.resolve(user)).thenReturn(context);
        when(mfaService.isPrivilegedRole(roles)).thenReturn(false);
        when(mfaService.requiredFor(userId)).thenReturn(false);
        when(refreshTokenService.issue(userId)).thenReturn(
                new RefreshTokenService.IssuedRefreshToken("refresh", Instant.now()));
        when(userService.credentialFor(userId)).thenReturn(credential);
        when(jwtAccessTokenService.createAccessToken(any())).thenReturn("access");
        when(jwtAccessTokenService.accessTokenLifetime()).thenReturn(Duration.ofMinutes(15));

        service.login(new LoginRequest("admin@example.test", "pw", null, null));

        var firstLoginOrder = inOrder(userService, subscriptionActivationRequestService);
        firstLoginOrder.verify(userService).refreshLoginState(user);
        firstLoginOrder.verify(userService).registerSuccessfulLogin(user);
        firstLoginOrder.verify(subscriptionActivationRequestService)
                .activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);
        verify(subscriptionActivationRequestService)
                .requestForHospitalAdminLogin(userId, organizationId);

        user.setLastLoginAt(Instant.now());
        service.login(new LoginRequest("admin@example.test", "pw", null, null));

        verify(subscriptionActivationRequestService).activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);
        verify(subscriptionActivationRequestService, org.mockito.Mockito.times(2))
                .requestForHospitalAdminLogin(userId, organizationId);
    }

    @Test
    void failedMfaChallengeCountsTowardAccountLockout() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        user.setEmail("doc@example.com");
        user.setStatus("ACTIVE");
        when(userRepository.findTop2ByEmailIgnoreCase("doc@example.com")).thenReturn(List.of(user));

        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setPasswordHash("hash");
        when(userService.credentialForUpdate(userId)).thenReturn(credential);
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        when(accessContextService.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, null, null, Set.of("HOSPITAL_ADMIN"), Set.of(), List.of(), Set.of()));
        when(mfaService.isPrivilegedRole(Set.of("HOSPITAL_ADMIN"))).thenReturn(true);
        when(mfaService.requiredFor(userId)).thenReturn(true);
        doThrow(new UnauthorizedException("AUTH_MFA_INVALID", "Multi-factor code is invalid"))
                .when(mfaService).verifyLogin(userId, "000000");

        assertThatThrownBy(() -> service.login(new LoginRequest("doc@example.com", "pw", null, "000000")))
                .isInstanceOf(UnauthorizedException.class);

        verify(userService).registerFailedLogin(credential);
    }

    @Test
    void activeSuperAdminRestrictionReturns429WithoutPasswordVerification() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(null);
        user.setEmail("platform@example.test");
        user.setStatus("ACTIVE");
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setLockedUntil(Instant.now().plusSeconds(120));

        when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull("platform@example.test"))
                .thenReturn(List.of(user));
        when(accessContextService.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, UUID.randomUUID(), null, Set.of("SUPER_ADMIN"), Set.of(), List.of(), Set.of()));
        when(userService.credentialForUpdate(userId)).thenReturn(credential);

        assertThatThrownBy(() -> service.login(new LoginRequest("platform@example.test", "pw", null, null)))
                .isInstanceOf(LoginRateLimitedException.class)
                .satisfies(error -> assertThat(((LoginRateLimitedException) error).getRetryAfterSeconds()).isPositive());

        verify(passwordEncoder, never()).matches(any(), any());
        verify(loginAuditService).record(userId, null, "platform@example.test", "LOGIN", false,
                "SUPER_ADMIN_RESTRICTION_REJECTED");
    }

    @Test
    void refreshRejectsPrivilegedUserWithoutMfaEnrollment() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        user.setStatus("ACTIVE");
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);

        when(refreshTokenService.requireActive("raw-refresh")).thenReturn(token);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(accessContextService.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, null, null, Set.of("HOSPITAL_ADMIN"), Set.of(), List.of(), Set.of()));
        when(mfaService.isPrivilegedRole(Set.of("HOSPITAL_ADMIN"))).thenReturn(true);
        when(mfaService.requiredFor(userId)).thenReturn(false);

        assertThatThrownBy(() -> service.refresh(new RefreshRequest("raw-refresh")))
                .isInstanceOf(UnauthorizedException.class);
        verify(refreshTokenService, never()).rotate(any());
    }

    @Test
    void refreshRejectsWhenPrivilegedMfaRecordNotEnabled() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        user.setStatus("ACTIVE");
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        UserMfa mfa = new UserMfa();
        mfa.setUserId(userId);
        mfa.setEnabled(false);

        when(refreshTokenService.requireActive("raw-refresh")).thenReturn(token);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(accessContextService.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, null, null, Set.of("HOSPITAL_ADMIN"), Set.of(), List.of(), Set.of()));
        when(mfaService.isPrivilegedRole(Set.of("HOSPITAL_ADMIN"))).thenReturn(true);
        when(mfaService.requiredFor(userId)).thenReturn(true);
        when(mfaService.requireRecord(userId)).thenReturn(mfa);

        assertThatThrownBy(() -> service.refresh(new RefreshRequest("raw-refresh")))
                .isInstanceOf(UnauthorizedException.class);
        verify(refreshTokenService, never()).rotate(any());
    }
}
