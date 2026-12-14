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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.request.LoginRequest;
import com.hms.modules.auth.service.AccessContextService;
import com.hms.modules.auth.service.AuthService;
import com.hms.common.exception.LoginRateLimitedException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.JwtAccessTokenService;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.modules.user.service.SessionManagementService;
import com.hms.modules.user.service.UserService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

        @Mock
        private UserRepository userRepository;
        @Mock
        private UserService userService;
        @Mock
        private RefreshTokenService refreshTokenService;
        @Mock
        private LoginAuditService loginAuditService;
        @Mock
        private AccessContextService accessContextService;
        @Mock
        private JwtAccessTokenService jwtAccessTokenService;
        @Mock
        private PasswordEncoder passwordEncoder;
        @Mock
        private PasswordResetService passwordResetService;
        @Mock
        private SessionManagementService sessionManagementService;
        @Mock
        private SubscriptionActivationRequestService subscriptionActivationRequestService;
        @Mock
        private RefreshTokenRepository refreshTokenRepository;
        @Mock
        private com.hms.modules.auth.service.TenantHostResolver tenantHostResolver;
        private AuthService service;

        @BeforeEach
        void setUp() {
                service = new AuthService(userRepository, userService, refreshTokenService, loginAuditService,
                                accessContextService, jwtAccessTokenService, passwordEncoder, passwordResetService,
                                sessionManagementService, subscriptionActivationRequestService, null, null, null,
                        refreshTokenRepository, tenantHostResolver);
        }

        @Test
        void logoutRevokesOnlyTheSubmittedUsersRefreshSession() {
                UUID hospitalUserId = UUID.randomUUID();
                String hospitalRefreshToken = "hospital-refresh-token";
                RefreshToken hospitalSession = new RefreshToken();
                hospitalSession.setUserId(hospitalUserId);
                when(refreshTokenService.findForLogout(hospitalRefreshToken)).thenReturn(Optional.of(hospitalSession));
                when(userRepository.findById(hospitalUserId)).thenReturn(Optional.empty());

                service.logout(hospitalUserId,
                                new com.hms.modules.auth.dto.request.LogoutRequest(hospitalRefreshToken));

                verify(refreshTokenService).findForLogout(hospitalRefreshToken);
                verify(refreshTokenService).revoke(hospitalRefreshToken);
                verify(refreshTokenService, never()).revokeAll(any());
                verify(loginAuditService).record(hospitalUserId, null, null, "LOGOUT", true, null);
                verifyNoMoreInteractions(refreshTokenService);
        }

        @Test
        void logoutRejectsARefreshSessionOwnedByAnotherAuthenticatedUser() {
                UUID currentUserId = UUID.randomUUID();
                UUID otherUserId = UUID.randomUUID();
                String refreshToken = "other-user-refresh-token";
                RefreshToken session = new RefreshToken();
                session.setUserId(otherUserId);
                when(refreshTokenService.findForLogout(refreshToken)).thenReturn(Optional.of(session));

                assertThatThrownBy(() -> service.logout(currentUserId,
                                new com.hms.modules.auth.dto.request.LogoutRequest(refreshToken)))
                                .isInstanceOf(UnauthorizedException.class);

                verify(refreshTokenService, never()).revoke(any());
        }

        @Test
        void logoutIsIdempotentWhenTheRefreshTokenIsMissingOrUnknown() {
                String refreshToken = "already-invalid-token";
                when(refreshTokenService.findForLogout(refreshToken)).thenReturn(Optional.empty());

                service.logout(UUID.randomUUID(),
                                new com.hms.modules.auth.dto.request.LogoutRequest(refreshToken));

                verify(refreshTokenService).findForLogout(refreshToken);
                verify(refreshTokenService, never()).revoke(any());
        }

        @Test
        void hospitalLogoutRetryDoesNotRevokeOrAuditAnAlreadyRevokedExactSession() {
                UUID userId = UUID.randomUUID();
                UUID organizationId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                String refreshToken = "matching-session-cookie";
                String host = "citycare.hms.com";
                RefreshToken session = new RefreshToken();
                session.setId(sessionId);
                session.setUserId(userId);
                session.setRevokedAt(Instant.now());
                User user = new User();
                user.setId(userId);
                user.setOrganizationId(organizationId);
                user.setEmail("admin@example.test");
                when(refreshTokenService.requireHospitalLogoutSession(sessionId, refreshToken))
                                .thenReturn(session);
                when(userRepository.findById(userId)).thenReturn(Optional.of(user));
                when(tenantHostResolver.classify(host)).thenReturn(new com.hms.modules.auth.service.TenantHostResolver.HostResolution(
                                com.hms.modules.auth.service.TenantHostResolver.HostType.TENANT,
                                host, organizationId));

                service.logoutHospitalSession(null, sessionId, refreshToken, host);

                verify(refreshTokenService).requireHospitalLogoutSession(sessionId, refreshToken);
                verify(refreshTokenRepository, never()).save(session);
                verify(loginAuditService, never()).record(any(), any(), any(), any(),
                                org.mockito.ArgumentMatchers.anyBoolean(), any());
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
                when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
                UserCredential credential = new UserCredential();
                credential.setUserId(userId);
                credential.setPasswordHash("hash");
                Set<String> roles = Set.of("HOSPITAL_ADMIN");
                AccessContextService.UserAccessContext context = new AccessContextService.UserAccessContext(
                                user, null, null, roles, Set.of(), List.of(), Set.of());

                when(userRepository.findTop2ByEmailIgnoreCase("admin@example.test")).thenReturn(List.of(user));
                when(userService.credentialForUpdate(userId)).thenReturn(credential);
                when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
                when(accessContextService.resolve(user)).thenReturn(context);
                when(refreshTokenService.issue(userId)).thenReturn(
                                new RefreshTokenService.IssuedRefreshToken("refresh", Instant.now()));
                when(userService.credentialFor(userId)).thenReturn(credential);
                when(jwtAccessTokenService.createAccessToken(any())).thenReturn("access");
                when(jwtAccessTokenService.accessTokenLifetime()).thenReturn(Duration.ofMinutes(15));

                service.login(new LoginRequest("admin@example.test", "pw", null));

                var firstLoginOrder = inOrder(userService, subscriptionActivationRequestService);
                firstLoginOrder.verify(userService).refreshLoginState(user);
                firstLoginOrder.verify(userService).registerSuccessfulLogin(user);
                firstLoginOrder.verify(subscriptionActivationRequestService)
                                .activateProvisionedSubscriptionsForFirstAdminLogin(userId, organizationId);
                verify(subscriptionActivationRequestService)
                                .requestForHospitalAdminLogin(userId, organizationId);

                user.setLastLoginAt(Instant.now());
                service.login(new LoginRequest("admin@example.test", "pw", null));

                verify(subscriptionActivationRequestService).activateProvisionedSubscriptionsForFirstAdminLogin(userId,
                                organizationId);
                verify(subscriptionActivationRequestService, org.mockito.Mockito.times(2))
                                .requestForHospitalAdminLogin(userId, organizationId);
                verify(refreshTokenService, org.mockito.Mockito.times(2)).issue(userId);
                verify(refreshTokenService, never()).issueHospitalV2(userId);
        }

        @Test
        void activeSuperAdminRestrictionReturns429WithoutPasswordVerification() {
                UUID userId = UUID.randomUUID();
                User user = new User();
                user.setId(userId);
                user.setOrganizationId(null);
                user.setEmail("platform@example.test");
                user.setStatus("ACTIVE");
                when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
                UserCredential credential = new UserCredential();
                credential.setUserId(userId);
                credential.setLockedUntil(Instant.now().plusSeconds(120));

                when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull("platform@example.test"))
                                .thenReturn(List.of(user));
                when(accessContextService.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                                user, null, UUID.randomUUID(), Set.of("SUPER_ADMIN"), Set.of(), List.of(), Set.of()));
                when(userService.credentialForUpdate(userId)).thenReturn(credential);

                assertThatThrownBy(() -> service.login(new LoginRequest("platform@example.test", "pw", null)))
                                .isInstanceOf(LoginRateLimitedException.class)
                                .satisfies(error -> assertThat(
                                                ((LoginRateLimitedException) error).getRetryAfterSeconds())
                                                .isPositive());

                verify(passwordEncoder, never()).matches(any(), any());
                verify(loginAuditService).record(userId, null, "platform@example.test", "LOGIN", false,
                                "SUPER_ADMIN_RESTRICTION_REJECTED");
        }

        @Test
        void platformLoginRejectsClientSuppliedHospitalOrganization() {
                LoginRequest request = new LoginRequest("owner@example.test", "pw", UUID.randomUUID());
                assertThatThrownBy(() -> service.loginPlatform(request, "127.0.0.1", "test-agent"))
                                .isInstanceOf(UnauthorizedException.class);
                verify(userRepository, never()).findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull(any());
                verify(userRepository, never()).findTop2ByEmailIgnoreCase(any());
        }

        @Test
        void platformLoginDoesNotFallBackToHospitalAccounts() {
                when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull("owner@example.test"))
                                .thenReturn(List.of());
                assertThatThrownBy(() -> service.loginPlatform(
                        new LoginRequest("owner@example.test", "pw"), "127.0.0.1", "test-agent"))
                                .isInstanceOf(UnauthorizedException.class);
                verify(userRepository, never()).findTop2ByEmailIgnoreCase("owner@example.test");
        }

        @Test
        void platformLoginAcceptsPlatformScopedSuperAdmin() {
                UUID userId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                User user = new User();
                user.setId(userId);
                user.setOrganizationId(null);
                user.setEmail("platform@example.test");
                user.setStatus("ACTIVE");
                when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
                UserCredential credential = new UserCredential();
                credential.setUserId(userId);
                credential.setPasswordHash("hash");
                AccessContextService.UserAccessContext context = new AccessContextService.UserAccessContext(
                                user, null, null, Set.of("SUPER_ADMIN"), Set.of(), List.of(), Set.of());

                when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull("platform@example.test"))
                                .thenReturn(List.of(user));
                when(accessContextService.resolve(user)).thenReturn(context);
                when(userService.credentialForUpdate(userId)).thenReturn(credential);
                when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
                when(refreshTokenService.issueSuperAdmin(userId)).thenReturn(
                                new RefreshTokenService.IssuedRefreshToken("refresh", Instant.now(), sessionId));
                when(userService.credentialFor(userId)).thenReturn(credential);
                when(jwtAccessTokenService.createAccessToken(any())).thenReturn("access");
                when(jwtAccessTokenService.accessTokenLifetime()).thenReturn(Duration.ofMinutes(15));

                var response = service.loginPlatform(
                        new LoginRequest("platform@example.test", "pw"), "127.0.0.1", "test-agent");

                assertThat(response.roles()).containsExactly("SUPER_ADMIN");
                assertThat(response.user().organizationId()).isNull();
                verify(refreshTokenService).issueSuperAdmin(userId);
        }

        @Test
        void hospitalV2LoginUsesServerValidatedTenantAndV2Protocol() {
                UUID userId = UUID.randomUUID();
                UUID organizationId = UUID.randomUUID();
                UUID sessionId = UUID.randomUUID();
                String host = "citycare.hms.com";
                User user = new User();
                user.setId(userId);
                user.setOrganizationId(organizationId);
                user.setEmail("owner@example.test");
                user.setStatus("ACTIVE");
                when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
                UserCredential credential = new UserCredential();
                credential.setUserId(userId);
                credential.setPasswordHash("hash");
                com.hms.modules.organization.entity.Organization organization =
                                org.mockito.Mockito.mock(com.hms.modules.organization.entity.Organization.class);
                when(organization.getId()).thenReturn(organizationId);
                when(organization.getName()).thenReturn("CityCare");
                when(organization.getCode()).thenReturn("CITYCARE");
                AccessContextService.UserAccessContext context = new AccessContextService.UserAccessContext(
                                user, organization, null, Set.of("HOSPITAL_OWNER"), Set.of(), List.of(), Set.of());
                when(userRepository.findTop2ByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId))
                                .thenReturn(List.of(user));
                when(tenantHostResolver.classify(host)).thenReturn(
                                new com.hms.modules.auth.service.TenantHostResolver.HostResolution(
                                                com.hms.modules.auth.service.TenantHostResolver.HostType.TENANT,
                                                host, organizationId));
                when(accessContextService.resolve(user)).thenReturn(context);
                when(userService.credentialForUpdate(userId)).thenReturn(credential);
                when(passwordEncoder.matches("pw", "hash")).thenReturn(true);
                when(refreshTokenService.issueHospitalV2(userId)).thenReturn(
                                new RefreshTokenService.IssuedRefreshToken("refresh", Instant.now(), sessionId));
                when(userService.credentialFor(userId)).thenReturn(credential);
                when(jwtAccessTokenService.createAccessToken(any())).thenReturn("access");
                when(jwtAccessTokenService.accessTokenLifetime()).thenReturn(Duration.ofMinutes(15));

                var response = service.loginHospitalV2(new LoginRequest("owner@example.test", "pw"),
                                organizationId, host, "127.0.0.1", "test-agent");

                assertThat(response.roles()).containsExactly("HOSPITAL_OWNER");
                verify(userRepository).findTop2ByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId);
                verify(refreshTokenService).issueHospitalV2(userId);
                verify(refreshTokenService, never()).issue(userId);
        }

        @Test
        void hospitalV2LoginRejectsPlatformHostBeforeAccountLookup() {
                UUID organizationId = UUID.randomUUID();
                String host = "hms.com";
                when(tenantHostResolver.classify(host)).thenReturn(
                                new com.hms.modules.auth.service.TenantHostResolver.HostResolution(
                                                com.hms.modules.auth.service.TenantHostResolver.HostType.PLATFORM,
                                                host, null));

                assertThatThrownBy(() -> service.loginHospitalV2(
                                new LoginRequest("owner@example.test", "pw"),
                                organizationId, host, "127.0.0.1", "test-agent"))
                                .isInstanceOf(UnauthorizedException.class);

                verify(userRepository, never()).findTop2ByEmailIgnoreCaseAndOrganizationId(any(), any());
        }

        @Test
        void trustedTenantOrganizationRejectsDifferentClientOrganization() {
                UUID trustedOrganizationId = UUID.randomUUID();
                LoginRequest request = new LoginRequest("owner@example.test", "pw", UUID.randomUUID());
                assertThatThrownBy(() -> service.login(request, trustedOrganizationId, "127.0.0.1", "test-agent"))
                                .isInstanceOf(UnauthorizedException.class);
                verify(userRepository, never()).findTop2ByEmailIgnoreCaseAndOrganizationId(any(), any());
        }
}
