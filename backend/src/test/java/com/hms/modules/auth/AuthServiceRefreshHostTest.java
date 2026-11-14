package com.hms.modules.auth;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.request.RefreshRequest;
import com.hms.modules.auth.service.AccessContextService;
import com.hms.modules.auth.service.AuthService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.hospitalurl.entity.HospitalUrl;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.user.entity.RefreshToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.RefreshTokenRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.modules.user.service.SessionManagementService;
import com.hms.modules.user.service.UserService;
import com.hms.security.JwtAccessTokenService;
import com.hms.modules.subscription.service.SubscriptionActivationRequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceRefreshHostTest {
    private static final String RAW = "refresh-secret";
    private final UserRepository users = mock(UserRepository.class);
    private final UserService userService = mock(UserService.class);
    private final RefreshTokenService refreshTokens = mock(RefreshTokenService.class);
    private final LoginAuditService audits = mock(LoginAuditService.class);
    private final AccessContextService contexts = mock(AccessContextService.class);
    private final JwtAccessTokenService jwt = mock(JwtAccessTokenService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final PasswordResetService resets = mock(PasswordResetService.class);
    private final SessionManagementService sessions = mock(SessionManagementService.class);
    private final UserBranchRepository userBranches = mock(UserBranchRepository.class);
    private final RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final HospitalUrlRepository hospitalUrls = mock(HospitalUrlRepository.class);
    private final TenantHostResolver resolver = new TenantHostResolver(organizations, hospitalUrls, "localhost", "admin,api,www");
    private final UUID userId = UUID.randomUUID();
    private final UUID cityCareId = UUID.randomUUID();
    private final UUID apolloId = UUID.randomUUID();
    private User user;
    private RefreshToken current;
    private Organization cityCare;
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, userService, refreshTokens, audits, contexts, jwt, passwordEncoder,
                resets, sessions, mock(SubscriptionActivationRequestService.class), userBranches, null, null,
                refreshTokenRepository, resolver);
        user = new User();
        user.setId(userId);
        user.setStatus("ACTIVE");
        user.setEmail("user@example.test");
        current = new RefreshToken();
        current.setUserId(userId);
        current.setTokenVersion(3L);
        current.setExpiresAt(Instant.now().plusSeconds(900));
        current.setAbsoluteExpiresAt(Instant.now().plusSeconds(7200));
        current.setIdleExpiresAt(Instant.now().plusSeconds(600));
        current.setLastActivityAt(Instant.now());
        when(refreshTokens.requireActiveForRefresh(RAW)).thenReturn(current);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(userService.credentialFor(userId)).thenReturn(new UserCredential());
        when(jwt.createAccessToken(any())).thenReturn("new-access-token");
        when(jwt.accessTokenLifetime()).thenReturn(Duration.ofMinutes(15));
        when(refreshTokens.rotate(current)).thenReturn(new RefreshTokenService.IssuedRefreshToken(
                "successor-token", Instant.now().plusSeconds(900), UUID.randomUUID()));

        cityCare = organization(cityCareId, "citycare");
        when(organizations.findById(cityCareId)).thenReturn(Optional.of(cityCare));
        when(hospitalUrls.findByUrlSlug("citycare")).thenReturn(Optional.of(activeUrl(cityCareId, "citycare")));
        Organization apollo = organization(apolloId, "apollo");
        when(organizations.findById(apolloId)).thenReturn(Optional.of(apollo));
        when(hospitalUrls.findByUrlSlug("apollo")).thenReturn(Optional.of(activeUrl(apolloId, "apollo")));
    }

    @Test
    void cityCareRefreshSucceedsOnlyOnCityCareHost() {
        prepareTenantUser(cityCareId, Set.of("DOCTOR"));

        var response = service.refresh(new RefreshRequest(RAW), "citycare.localhost");

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        verify(refreshTokens).rotate(current);
    }

    @Test
    void cityCareTokenOnApolloHostIsRejectedBeforeRotation() {
        prepareTenantUser(cityCareId, Set.of("DOCTOR"));

        assertRejectedWithoutRotation("apollo.localhost");
    }

    @Test
    void hospitalTokenOnPlatformApexIsRejectedBeforeRotation() {
        prepareTenantUser(cityCareId, Set.of("DOCTOR"));

        assertRejectedWithoutRotation("localhost");
    }

    @Test
    void superAdminRefreshSucceedsOnPlatformApex() {
        preparePlatformUser();

        assertThat(service.refresh(new RefreshRequest(RAW), "localhost").accessToken())
                .isEqualTo("new-access-token");
        verify(refreshTokens).rotate(current);
    }

    @Test
    void superAdminRefreshOnHospitalHostIsRejectedBeforeRotation() {
        preparePlatformUser();

        assertRejectedWithoutRotation("citycare.localhost");
    }

    @Test
    void missingReservedUnknownAndInactiveHostsAreRejectedBeforeRotation() {
        prepareTenantUser(cityCareId, Set.of("DOCTOR"));
        for (String host : new String[] {null, " ", "admin.localhost", "missing.localhost", "nested.citycare.localhost"}) {
            assertRejectedWithoutRotation(host);
        }
        Organization inactive = organization(cityCareId, "citycare");
        inactive.setStatus("SUSPENDED");
        when(organizations.findById(cityCareId)).thenReturn(Optional.of(inactive));
        assertRejectedWithoutRotation("citycare.localhost");
    }

    private void prepareTenantUser(UUID organizationId, Set<String> roleCodes) {
        user.setOrganizationId(organizationId);
        Organization organization = organizationId.equals(cityCareId) ? cityCare : organization(apolloId, "apollo");
        when(contexts.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                user, organization, null, roleCodes, Set.of(), List.of(), Set.of()));
    }

    private void preparePlatformUser() {
        user.setOrganizationId(null);
        when(contexts.resolve(user)).thenReturn(new AccessContextService.UserAccessContext(
                user, null, null, Set.of("SUPER_ADMIN"), Set.of(), List.of(), Set.of()));
    }

    private void assertRejectedWithoutRotation(String host) {
        assertThatThrownBy(() -> service.refresh(new RefreshRequest(RAW), host))
                .isInstanceOf(UnauthorizedException.class);
        verify(refreshTokens, never()).rotate(any());
    }

    private static Organization organization(UUID id, String slug) {
        Organization organization = new Organization();
        try {
            var field = com.hms.common.persistence.ApplicationAssignedUuidAuditEntity.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(organization, id);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
        organization.setSlug(slug);
        organization.setName(slug);
        organization.setCode(slug.toUpperCase());
        organization.setStatus("ACTIVE");
        return organization;
    }

    private static HospitalUrl activeUrl(UUID organizationId, String slug) {
        HospitalUrl url = new HospitalUrl();
        url.setOrganizationId(organizationId);
        url.setUrlSlug(slug);
        url.setStatus(HospitalUrl.STATUS_ACTIVE);
        return url;
    }
}
