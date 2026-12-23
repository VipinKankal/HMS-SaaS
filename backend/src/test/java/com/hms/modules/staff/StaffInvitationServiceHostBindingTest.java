package com.hms.modules.staff;

import com.hms.common.exception.UnauthorizedException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.hospitalurl.entity.HospitalUrl;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.staff.dto.request.StaffInvitationAcceptRequest;
import com.hms.modules.staff.entity.StaffInvitation;
import com.hms.modules.staff.repository.StaffInvitationRepository;
import com.hms.modules.staff.repository.StaffOnboardingChecklistRepository;
import com.hms.modules.staff.service.StaffInvitationService;
import com.hms.modules.staff.service.StaffScopeService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class StaffInvitationServiceHostBindingTest {
    private static final String RAW_TOKEN = "staff-invite-token";
    private final StaffInvitationRepository invitations = mock(StaffInvitationRepository.class);
    private final StaffOnboardingChecklistRepository checklists = mock(StaffOnboardingChecklistRepository.class);
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final BranchRepository branches = mock(BranchRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final UserBranchRepository userBranches = mock(UserBranchRepository.class);
    private final UserCredentialRepository credentials = mock(UserCredentialRepository.class);
    private final UserRoleRepository userRoles = mock(UserRoleRepository.class);
    private final RoleRepository roleRepository = mock(RoleRepository.class);
    private final StaffScopeService scope = mock(StaffScopeService.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final NotificationEventPublisher notifications = mock(NotificationEventPublisher.class);
    private final AuditService audit = mock(AuditService.class);
    private final UserService userService = mock(UserService.class);
    private final TenantRoleProvisioner roles = mock(TenantRoleProvisioner.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final HospitalUrlRepository hospitalUrls = mock(HospitalUrlRepository.class);
    private final TenantHostResolver resolver = new TenantHostResolver(organizations, hospitalUrls, "hms.com", "admin,api,www");
    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private Organization organization;
    private StaffInvitation invitation;
    private StaffInvitationService service;

    @BeforeEach
    void setUp() {
        organization = new Organization();
        try {
            var id = com.hms.common.persistence.ApplicationAssignedUuidAuditEntity.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(organization, organizationId);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
        organization.setSlug("citycare");
        organization.setName("City Care");
        organization.setStatus("ACTIVE");
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization));
        HospitalUrl url = new HospitalUrl();
        url.setOrganizationId(organizationId);
        url.setUrlSlug("citycare");
        url.setStatus(HospitalUrl.STATUS_ACTIVE);
        when(hospitalUrls.findByUrlSlug("citycare")).thenReturn(Optional.of(url));
        service = new StaffInvitationService(invitations, checklists, organizations, branches, users,
                userBranches, credentials, userRoles, roleRepository, scope,
                authorization, notifications, audit, userService, roles, resolver, 48,
                "https://{slug}.hms.com/accept-invitation?token=__TOKEN__", jdbc);

        invitation = new StaffInvitation();
        invitation.setOrganizationId(organizationId);
        invitation.setBranchId(branchId);
        invitation.setUserId(userId);
        invitation.setEmail("staff@citycare.test");
        invitation.setRoleCode("RECEPTIONIST");
        invitation.setTokenHash(hash(RAW_TOKEN));
        invitation.setStatus(StaffInvitation.STATUS_SENT);
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));
        when(invitations.findByTokenHash(hash(RAW_TOKEN))).thenReturn(Optional.of(invitation));
    }

    @Test
    void activeMatchingTenantCanValidateInvitation() {
        var result = service.validate(RAW_TOKEN, "citycare.hms.com");

        assertThat(result.valid()).isTrue();
        assertThat(result.organizationId()).isEqualTo(organizationId);
    }

    @Test
    void activeMatchingTenantCanAcceptInvitation() {
        User staff = new User();
        staff.setId(userId);
        staff.setOrganizationId(organizationId);
        staff.setEmail(invitation.getEmail());
        staff.setStatus("ACTIVE");
        staff.setAccountStatus("PENDING_ACTIVATION");
        Role role = new Role();
        role.setId(UUID.randomUUID());
        when(invitations.findByTokenHashForUpdate(hash(RAW_TOKEN))).thenReturn(Optional.of(invitation));
        when(users.findById(userId)).thenReturn(Optional.of(staff));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(), any(), any())).thenReturn(true);
        when(roles.ensureRole(organizationId, "RECEPTIONIST")).thenReturn(role);
        when(checklists.findByUserId(userId)).thenReturn(Optional.empty());

        var result = service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"), "citycare.hms.com");

        assertThat(result.staffId()).isEqualTo(userId);
        assertThat(invitation.getStatus()).isEqualTo(StaffInvitation.STATUS_ACCEPTED);
        verify(userService).activateAccountWithPassword(userId, "Str0ngPass!");
    }

    @Test
    void invalidPlatformReservedUnknownAndMissingHostsFailClosedBeforeTokenLookup() {
        for (String host : new String[] {"hms.com", "admin.hms.com", "missing.hms.com", null, " "}) {
            assertThatThrownBy(() -> service.validate(RAW_TOKEN, host)).isInstanceOf(UnauthorizedException.class);
            assertThatThrownBy(() -> service.accept(
                    new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"), host))
                    .isInstanceOf(UnauthorizedException.class);
        }
        verifyNoInteractions(invitations);
    }

    @Test
    void inactiveTenantUrlFailsClosed() {
        HospitalUrl locked = new HospitalUrl();
        locked.setOrganizationId(organizationId);
        locked.setUrlSlug("citycare");
        locked.setStatus(HospitalUrl.STATUS_LOCKED);
        when(hospitalUrls.findByUrlSlug("citycare")).thenReturn(Optional.of(locked));

        assertThatThrownBy(() -> service.validate(RAW_TOKEN, "citycare.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(invitations);
    }

    @Test
    void inactiveOrganizationDoesNotResolveAsTenant() {
        organization.setStatus("SUSPENDED");

        assertThatThrownBy(() -> service.validate(RAW_TOKEN, "citycare.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(invitations);
    }

    @Test
    void anotherActiveHospitalHostCannotUseThisInvitationForEitherOperation() {
        UUID otherOrganizationId = UUID.randomUUID();
        Organization otherOrganization = new Organization();
        setOrganizationId(otherOrganization, otherOrganizationId);
        otherOrganization.setSlug("apollo");
        otherOrganization.setName("Apollo");
        otherOrganization.setStatus("ACTIVE");
        when(organizations.findById(otherOrganizationId)).thenReturn(Optional.of(otherOrganization));
        HospitalUrl otherUrl = new HospitalUrl();
        otherUrl.setOrganizationId(otherOrganizationId);
        otherUrl.setUrlSlug("apollo");
        otherUrl.setStatus(HospitalUrl.STATUS_ACTIVE);
        when(hospitalUrls.findByUrlSlug("apollo")).thenReturn(Optional.of(otherUrl));
        when(invitations.findByTokenHashForUpdate(hash(RAW_TOKEN))).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.validate(RAW_TOKEN, "apollo.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.accept(
                new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"), "apollo.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
        verify(users, never()).findById(any());
        verify(userService, never()).activateAccountWithPassword(any(), anyString());
    }

    @Test
    void invalidExpiredRevokedAndUsedTokensRemainRejected() {
        assertThatThrownBy(() -> service.validate("not-a-token", "citycare.hms.com"))
                .isInstanceOf(ResourceNotFoundException.class);

        invitation.setStatus(StaffInvitation.STATUS_REVOKED);
        when(invitations.findByTokenHashForUpdate(hash(RAW_TOKEN))).thenReturn(Optional.of(invitation));
        assertThatThrownBy(() -> service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"),
                "citycare.hms.com")).isInstanceOf(BusinessValidationException.class);

        invitation.setStatus(StaffInvitation.STATUS_ACCEPTED);
        assertThatThrownBy(() -> service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"),
                "citycare.hms.com")).isInstanceOf(BusinessValidationException.class);

        invitation.setStatus(StaffInvitation.STATUS_SENT);
        invitation.setExpiresAt(Instant.now().minusSeconds(1));
        assertThatThrownBy(() -> service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"),
                "citycare.hms.com")).isInstanceOf(BusinessValidationException.class);
        assertThat(invitation.getStatus()).isEqualTo(StaffInvitation.STATUS_EXPIRED);
    }

    @Test
    void inactiveBranchOrAccountStillPreventsAcceptance() {
        User staff = new User();
        staff.setId(userId);
        staff.setOrganizationId(organizationId);
        staff.setEmail(invitation.getEmail());
        staff.setStatus("ACTIVE");
        staff.setAccountStatus("PENDING_ACTIVATION");
        when(invitations.findByTokenHashForUpdate(hash(RAW_TOKEN))).thenReturn(Optional.of(invitation));
        when(users.findById(userId)).thenReturn(Optional.of(staff));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(), any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"),
                "citycare.hms.com")).isInstanceOf(BusinessValidationException.class);
        verify(userService, never()).activateAccountWithPassword(any(), anyString());
    }

    @Test
    void invitationMustStillMatchTheStaffAccountEmail() {
        User staff = new User();
        staff.setId(userId);
        staff.setOrganizationId(organizationId);
        staff.setEmail("different@citycare.test");
        staff.setStatus("ACTIVE");
        staff.setAccountStatus("PENDING_ACTIVATION");
        when(invitations.findByTokenHashForUpdate(hash(RAW_TOKEN))).thenReturn(Optional.of(invitation));
        when(users.findById(userId)).thenReturn(Optional.of(staff));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!"),
                "citycare.hms.com")).isInstanceOf(BusinessValidationException.class);
        verify(userService, never()).activateAccountWithPassword(any(), anyString());
    }

    @Test
    void invitationFromAnotherOrganizationIsRejected() {
        UUID otherOrganization = UUID.randomUUID();
        invitation.setOrganizationId(otherOrganization);

        assertThatThrownBy(() -> service.validate(RAW_TOKEN, "citycare.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
        verify(invitations).findByTokenHash(hash(RAW_TOKEN));
    }

    @Test
    void legacyHostlessOverloadsFailClosed() {
        assertThatThrownBy(() -> service.validate(RAW_TOKEN)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.accept(new StaffInvitationAcceptRequest(RAW_TOKEN, "Str0ngPass!")))
                .isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(invitations);
    }

    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void setOrganizationId(Organization organization, UUID id) {
        try {
            var field = com.hms.common.persistence.ApplicationAssignedUuidAuditEntity.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(organization, id);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }
}
