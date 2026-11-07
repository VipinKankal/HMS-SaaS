package com.hms.modules.invitation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.AuthorizationService;
import com.hms.security.PlatformAccessService;
import com.hms.modules.invitation.dto.request.HospitalOwnerInvitationRequest;
import com.hms.modules.invitation.dto.request.InvitationAcceptRequest;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import com.hms.modules.invitation.dto.response.InvitationAcceptResponse;
import com.hms.modules.invitation.dto.response.InvitationValidateResponse;
import com.hms.modules.invitation.entity.HospitalOwnerInvitation;
import com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;

@ExtendWith(MockitoExtension.class)
class HospitalOwnerInvitationServiceTest {

    @Mock private HospitalOwnerInvitationRepository repository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private UserRepository userRepository;
    @Mock private PlatformAccessService access;
    @Mock private AuthorizationService authorization;
    @Mock private NotificationEventPublisher notificationPublisher;
    @Mock private AuditService auditService;
    @Mock private UserService userService;
    @Mock private TenantRoleProvisioner roleProvisioner;
    @Mock private TenantHostResolver tenantHostResolver;
    @Mock private com.hms.modules.onboarding.repository.BranchOnboardingRepository onboardingRepository;

    private HospitalOwnerInvitationService service;

    @BeforeEach
    void setUp() {
        service = new HospitalOwnerInvitationService(
                repository, organizationRepository, branchRepository, userRepository, null,
                access, authorization, notificationPublisher, auditService,
                userService, roleProvisioner,
                72L,
                "https://{slug}.app.hms-saas.local/accept-invitation?token=__TOKEN__",
                "http://{slug}.vishukankal.com/login", null, onboardingRepository);
    }

    @Test
    void createPersistsHashedTokenAndPublishesInvitation() {
        UUID organizationId = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getName()).thenReturn("City General Hospital");
        when(organization.getSlug()).thenReturn("10922");
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(authorization.currentUserId()).thenReturn(createdBy);
        var approvedBranch = new com.hms.modules.onboarding.entity.BranchOnboarding();
        approvedBranch.setStatus("APPROVED");
        approvedBranch.setReviewedAt(Instant.now());
        when(onboardingRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(approvedBranch));
        when(repository.save(any(HospitalOwnerInvitation.class))).thenAnswer(invocation -> {
            HospitalOwnerInvitation entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        HospitalOwnerInvitationResponse response = service.create(
                new HospitalOwnerInvitationRequest(organizationId, "Owner@Example.com", "HOSPITAL_OWNER", null));

        verify(access).requireAdministrator();
        verify(access).requireOrganization(organizationId);
        verify(notificationPublisher).publish(any(NotificationEvent.class));

        assertThat(response.id()).isNotNull();
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.email()).isEqualTo("owner@example.com");
        assertThat(response.status()).isEqualTo(HospitalOwnerInvitation.STATUS_PENDING);
        assertThat(response.roleCode()).isEqualTo("HOSPITAL_OWNER");
        assertThat(response.expiresAt()).isAfter(java.time.Instant.now());
        assertThat(response.inviteUrl()).startsWith("https://10922.app.hms-saas.local/accept-invitation?token=");
        assertThat(response.inviteUrl()).doesNotContain("null");
    }

    @Test
    void ownerInvitationIsDeniedWithoutAuthorizedBranchOrPlatformOnboarding() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));

        assertThatThrownBy(() -> service.create(new HospitalOwnerInvitationRequest(
                organizationId, "owner@example.com", "HOSPITAL_OWNER", null)))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(error -> assertThat(((BusinessValidationException) error).getCode())
                        .isEqualTo("OWNER_INVITATION_LOCKED"));
        verify(repository, never()).save(any());
        verify(notificationPublisher, never()).publish(any());
    }

    @Test
    void ownerInvitesAdministratorPinnedToBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getName()).thenReturn("City General Hospital");
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(authorization.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(authorization.currentUserId()).thenReturn(createdBy);
        Branch branch = mock(Branch.class);
        when(branch.getStatus()).thenReturn("ACTIVE");
        when(branchRepository.findByIdAndOrganizationId(branchId, organizationId)).thenReturn(Optional.of(branch));
        when(repository.save(any(HospitalOwnerInvitation.class))).thenAnswer(invocation -> {
            HospitalOwnerInvitation entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        HospitalOwnerInvitationResponse response = service.create(new HospitalOwnerInvitationRequest(
                organizationId, "admin@example.com", "HOSPITAL_ADMIN", branchId));

        verify(authorization).requireOrganizationMatch(organizationId);
        verify(access, never()).requireAdministrator();
        assertThat(response.roleCode()).isEqualTo("HOSPITAL_ADMIN");
        assertThat(response.branchId()).isEqualTo(branchId);
    }

    @Test
    void ownerInvitationRequiresBranch() {
        UUID organizationId = UUID.randomUUID();
        when(authorization.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        Organization organization = mock(Organization.class);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));

        assertThatThrownBy(() -> service.create(new HospitalOwnerInvitationRequest(
                organizationId, "admin@example.com", "HOSPITAL_ADMIN", null)))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void acceptCreatesOwnerScopedToAllActiveBranches() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getStatus()).thenReturn("ACTIVE");
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        Branch branchA = mock(Branch.class);
        when(branchA.getId()).thenReturn(UUID.randomUUID());
        Branch branchB = mock(Branch.class);
        when(branchB.getId()).thenReturn(UUID.randomUUID());
        when(branchRepository.findByOrganizationIdAndStatusOrderByNameAsc(organizationId, "ACTIVE"))
                .thenReturn(List.of(branchA, branchB));
        User user = new User();
        user.setId(userId);
        when(userService.createUser(eq(organizationId), any(), any(), any(), eq("owner@example.com"),
                any(), any(), eq("ACTIVE"), any(), eq(false))).thenReturn(user);
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(roleProvisioner.ensureRole(organizationId, "HOSPITAL_OWNER")).thenReturn(role);

        InvitationAcceptResponse response = service.accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!"));

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.roleCode()).isEqualTo("HOSPITAL_OWNER");
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_ACCEPTED);
        verify(roleProvisioner).ensureRoleAssignment(eq(userId), eq(organizationId), any(), eq(null), eq(userId));
        verify(roleProvisioner, org.mockito.Mockito.times(2))
                .ensureBranchAssignment(eq(userId), eq(organizationId), any(), eq(userId));
    }

    @Test
    void hostBoundAcceptanceIsTransactionalForItsPessimisticTokenLock() throws Exception {
        assertThat(HospitalOwnerInvitationService.class
                .getMethod("accept", InvitationAcceptRequest.class, String.class)
                .isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void acceptRejectsEmailMismatch() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(new InvitationAcceptRequest(
                "raw-token", "someone-else@example.com", "Jane", null, "Doe", null, "Secret123!")))
                .isInstanceOf(BusinessValidationException.class);
        verify(userService, never()).createUser(any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void acceptRejectsExpiredInvitation() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        invitation.setExpiresAt(Instant.now().minusSeconds(60));
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!")))
                .isInstanceOf(BusinessValidationException.class);
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_EXPIRED);
    }

    @Test
    void acceptRejectsAlreadyAcceptedInvitation() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        invitation.setStatus(HospitalOwnerInvitation.STATUS_ACCEPTED);
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!")))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void validateReturnsHospitalAndBranchForPendingInvitation() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        HospitalOwnerInvitation invitation =
                pendingInvitation(organizationId, "admin@example.com", "HOSPITAL_ADMIN", branchId);
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(invitation));
        Organization organization = mock(Organization.class);
        when(organization.getName()).thenReturn("City General Hospital");
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        Branch branch = mock(Branch.class);
        when(branch.getName()).thenReturn("Main Campus");
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));

        InvitationValidateResponse response = service.validate("raw-token");

        assertThat(response.valid()).isTrue();
        assertThat(response.organizationName()).isEqualTo("City General Hospital");
        assertThat(response.branchName()).isEqualTo("Main Campus");
        assertThat(response.roleCode()).isEqualTo("HOSPITAL_ADMIN");
    }

    @Test
    void validateFlagsExpiredInvitation() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        invitation.setExpiresAt(Instant.now().minusSeconds(60));
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(invitation));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.empty());

        InvitationValidateResponse response = service.validate("raw-token");

        assertThat(response.valid()).isFalse();
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_EXPIRED);
    }

    @Test
    void validateRejectsTokenOnAnotherTenantHost() {
        UUID invitationOrganization = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(invitationOrganization, "owner@example.com", null, null);
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(invitation));
        when(tenantHostResolver.isTenantHost("other.lvh.me")).thenReturn(true);
        when(tenantHostResolver.requireKnownOrganizationForLogin("other.lvh.me")).thenReturn(UUID.randomUUID());

        HospitalOwnerInvitationService tenantBoundService = new HospitalOwnerInvitationService(
                repository, organizationRepository, branchRepository, userRepository, access, authorization,
                notificationPublisher, auditService, userService, roleProvisioner, 72L,
                "http://{slug}.lvh.me:5173/accept-invitation?token=__TOKEN__",
                "http://{slug}.lvh.me:5173/login", tenantHostResolver);

        assertThatThrownBy(() -> tenantBoundService.validate("raw-token", "other.lvh.me"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void acceptRejectsTokenOnAnotherTenantHostBeforeCreatingAnAccount() {
        UUID invitationOrganization = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(invitationOrganization, "owner@example.com", null, null);
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));
        when(tenantHostResolver.isTenantHost("other.lvh.me")).thenReturn(true);
        when(tenantHostResolver.requireKnownOrganizationForLogin("other.lvh.me")).thenReturn(UUID.randomUUID());

        HospitalOwnerInvitationService tenantBoundService = new HospitalOwnerInvitationService(
                repository, organizationRepository, branchRepository, userRepository, access, authorization,
                notificationPublisher, auditService, userService, roleProvisioner, 72L,
                "http://{slug}.lvh.me:5173/accept-invitation?token=__TOKEN__",
                "http://{slug}.lvh.me:5173/login", tenantHostResolver);

        assertThatThrownBy(() -> tenantBoundService.accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!"), "other.lvh.me"))
                .isInstanceOf(UnauthorizedException.class);
        verify(userService, never()).createUser(any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    private static HospitalOwnerInvitation pendingInvitation(UUID organizationId, String email,
                                                            String roleCode, UUID branchId) {
        HospitalOwnerInvitation invitation = new HospitalOwnerInvitation();
        invitation.setId(UUID.randomUUID());
        invitation.setOrganizationId(organizationId);
        invitation.setEmail(email);
        invitation.setRoleCode(roleCode);
        invitation.setBranchId(branchId);
        invitation.setStatus(HospitalOwnerInvitation.STATUS_PENDING);
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));
        return invitation;
    }
}
