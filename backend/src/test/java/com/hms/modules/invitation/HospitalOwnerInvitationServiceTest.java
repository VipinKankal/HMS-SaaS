package com.hms.modules.invitation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantHostResolver.HostResolution;
import com.hms.modules.auth.service.TenantHostResolver.HostType;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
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
import com.hms.modules.invitation.service.InvitationTokenService;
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
    private static final String HOSPITAL_HOST = "citycare.hms.com";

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
    @Mock private InvitationTokenService invitationTokenService;

    private HospitalOwnerInvitationService service;

    @BeforeEach
    void setUp() {
        service = new HospitalOwnerInvitationService(
                repository, organizationRepository, branchRepository, userRepository, null,
                access, authorization, notificationPublisher, auditService,
                userService, roleProvisioner,
                72L,
                "https://{slug}.app.hms-saas.local/accept-invitation?token=__TOKEN__",
                "http://{slug}.vishukankal.com/login", null, onboardingRepository, invitationTokenService);
        lenient().when(invitationTokenService.tokenFor(any(HospitalOwnerInvitation.class))).thenReturn("test-token");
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
        ArgumentCaptor<NotificationEvent> event = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notificationPublisher).publish(event.capture());
        assertThat(event.getValue().templateParams().get("inviteUrl"))
                .isEqualTo("__HMS_INVITATION_URL_" + response.id() + "__");
        assertThat(String.valueOf(event.getValue().templateParams().get("inviteUrl"))).doesNotContain("test-token");
    }

    @Test
    void resendOwnerInvitationIncludesHospitalAndMainBranchTemplateVariables() {
        UUID organizationId = UUID.randomUUID();
        UUID createdBy = UUID.randomUUID();
        HospitalOwnerInvitation existing = pendingInvitation(
                organizationId, "owner@example.com", "HOSPITAL_OWNER", null);
        existing.setCreatedAt(Instant.now().minusSeconds(600));
        Organization organization = mock(Organization.class);
        Map<UUID, HospitalOwnerInvitation> savedInvitations = new HashMap<>();
        savedInvitations.put(existing.getId(), existing);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getName()).thenReturn("City General Hospital");
        when(organization.getSlug()).thenReturn("city-general");
        when(repository.findById(any())).thenAnswer(invocation ->
                Optional.ofNullable(savedInvitations.get(invocation.getArgument(0))));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        var onboarding = new com.hms.modules.onboarding.entity.BranchOnboarding();
        onboarding.setRequestSource("SUPER_ADMIN_ONBOARDING");
        when(onboardingRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(onboarding));
        Branch mainBranch = new Branch();
        mainBranch.setMainBranch(true);
        mainBranch.setName("City Main");
        when(branchRepository.findByOrganizationIdOrderByNameAsc(organizationId)).thenReturn(List.of(mainBranch));
        when(authorization.currentUserId()).thenReturn(createdBy);
        when(repository.save(any(HospitalOwnerInvitation.class))).thenAnswer(invocation -> {
            HospitalOwnerInvitation entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(UUID.randomUUID());
            savedInvitations.put(entity.getId(), entity);
            return entity;
        });
        when(repository.existsByOrganizationIdAndEmailAndStatus(
                organizationId, "owner@example.com", HospitalOwnerInvitation.STATUS_PENDING)).thenReturn(false);

        service.resend(existing.getId());

        ArgumentCaptor<NotificationEvent> event = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notificationPublisher).publish(event.capture());
        assertThat(event.getValue().templateParams())
                .containsEntry("mainBranchName", "City Main")
                .containsEntry("hospitalUrl", "http://city-general.vishukankal.com/login");
    }

    @ParameterizedTest
    @ValueSource(strings = {"EXPIRED", "REVOKED", "FAILED"})
    void resendReissuesExpiredRevokedAndFailedInvitations(String status) {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation existing = pendingInvitation(
                organizationId, "owner@example.com", "HOSPITAL_OWNER", null);
        existing.setStatus(status);
        existing.setTokenHash("old-hash");
        existing.setCreatedAt(Instant.now().minusSeconds(600));
        if (HospitalOwnerInvitation.STATUS_EXPIRED.equals(status)) {
            existing.setExpiresAt(Instant.now().minusSeconds(60));
        }
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getName()).thenReturn("City General Hospital");
        when(organization.getSlug()).thenReturn("city-general");
        Map<UUID, HospitalOwnerInvitation> savedInvitations = new HashMap<>();
        savedInvitations.put(existing.getId(), existing);
        when(repository.findById(any())).thenAnswer(invocation ->
                Optional.ofNullable(savedInvitations.get(invocation.getArgument(0))));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        var onboarding = new com.hms.modules.onboarding.entity.BranchOnboarding();
        onboarding.setRequestSource("SUPER_ADMIN_ONBOARDING");
        when(onboardingRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(onboarding));
        when(repository.existsByOrganizationIdAndEmailAndStatus(
                organizationId, "owner@example.com", HospitalOwnerInvitation.STATUS_PENDING)).thenReturn(false);
        when(repository.save(any(HospitalOwnerInvitation.class))).thenAnswer(invocation -> {
            HospitalOwnerInvitation entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(UUID.randomUUID());
            savedInvitations.put(entity.getId(), entity);
            return entity;
        });
        when(invitationTokenService.tokenFor(any(HospitalOwnerInvitation.class))).thenAnswer(invocation -> {
            HospitalOwnerInvitation entity = invocation.getArgument(0);
            return entity.getId() + ":" + entity.getExpiresAt().toEpochMilli();
        });

        HospitalOwnerInvitationResponse response = service.resend(existing.getId());

        assertThat(response.id()).isNotEqualTo(existing.getId());
        assertThat(response.status()).isEqualTo(HospitalOwnerInvitation.STATUS_PENDING);
        assertThat(response.expiresAt()).isAfter(Instant.now());
        ArgumentCaptor<HospitalOwnerInvitation> saved = ArgumentCaptor.forClass(HospitalOwnerInvitation.class);
        verify(repository, org.mockito.Mockito.atLeastOnce()).save(saved.capture());
        assertThat(saved.getAllValues().get(saved.getAllValues().size() - 1).getTokenHash())
                .isNotEqualTo("old-hash").hasSize(64);
        assertThat(existing.getStatus()).isEqualTo(status);
        verify(auditService).record(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.action().equals("INVITATION_REISSUED")));
        verify(notificationPublisher).publish(any(NotificationEvent.class));
    }

    @Test
    void createRejectsAnExistingOwnerAccount() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        var onboarding = new com.hms.modules.onboarding.entity.BranchOnboarding();
        onboarding.setRequestSource("SUPER_ADMIN_ONBOARDING");
        when(onboardingRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId))
                .thenReturn(List.of(onboarding));
        when(userRepository.existsByEmailIgnoreCaseAndOrganizationId("owner@example.com", organizationId))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(new HospitalOwnerInvitationRequest(
                organizationId, "owner@example.com", "HOSPITAL_OWNER", null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(error -> assertThat(((ConflictException) error).getCode()).isEqualTo("USER_EMAIL_EXISTS"));
        verify(repository, never()).save(any());
    }

    @Test
    void resendRejectsAnExistingAdministratorAccount() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(
                organizationId, "admin@example.com", "HOSPITAL_ADMIN", branchId);
        invitation.setCreatedAt(Instant.now().minusSeconds(600));
        when(repository.findById(invitation.getId())).thenReturn(Optional.of(invitation));
        when(userRepository.existsByEmailIgnoreCaseAndOrganizationId("admin@example.com", organizationId))
                .thenReturn(true);

        assertThatThrownBy(() -> service.resend(invitation.getId()))
                .isInstanceOf(ConflictException.class)
                .satisfies(error -> assertThat(((ConflictException) error).getCode()).isEqualTo("USER_EMAIL_EXISTS"));
        verify(repository, never()).save(any());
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
    void ownerAdminInvitationLinksToUnlockedBranchOnboarding() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(authorization.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(authorization.currentUserId()).thenReturn(UUID.randomUUID());
        Branch branch = mock(Branch.class);
        when(branch.getStatus()).thenReturn("INACTIVE");
        when(branchRepository.findByIdAndOrganizationId(branchId, organizationId)).thenReturn(Optional.of(branch));
        var onboarding = approvedUnlockedOnboarding();
        when(onboardingRepository.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(
                branchId, com.hms.modules.onboarding.entity.BranchOnboarding.STATUS_CANCELLED))
                .thenReturn(Optional.of(onboarding));
        when(repository.save(any(HospitalOwnerInvitation.class))).thenAnswer(invocation -> {
            HospitalOwnerInvitation entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        HospitalOwnerInvitationResponse response = service.create(new HospitalOwnerInvitationRequest(
                organizationId, "admin@example.com", "HOSPITAL_ADMIN", branchId));

        assertThat(onboarding.getInvitationId()).isEqualTo(response.id());
        assertThat(onboarding.getAdminEmail()).isEqualTo("admin@example.com");
        assertThat(onboarding.getStatus())
                .isEqualTo(com.hms.modules.onboarding.entity.BranchOnboarding.STATUS_INVITED);
        verify(onboardingRepository).save(onboarding);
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

        InvitationAcceptResponse response = tenantBoundService(organizationId).accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!"), HOSPITAL_HOST);

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.roleCode()).isEqualTo("HOSPITAL_OWNER");
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_ACCEPTED);
        verify(roleProvisioner).ensureRoleAssignment(eq(userId), eq(organizationId), any(), eq(null), eq(userId));
        verify(roleProvisioner, org.mockito.Mockito.times(2))
                .ensureBranchAssignment(eq(userId), eq(organizationId), any(), eq(userId));
    }

    @Test
    void acceptLinksAnExistingOwnerAdminInvitationToAnUnlockedBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(
                organizationId, "admin@example.com", "HOSPITAL_ADMIN", branchId);
        invitation.setId(invitationId);
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(organization.getStatus()).thenReturn("ACTIVE");
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(userRepository.existsByOrganizationIdAndRoleCode(organizationId, "HOSPITAL_OWNER")).thenReturn(true);
        Branch branch = mock(Branch.class);
        when(branch.getId()).thenReturn(branchId);
        when(branch.getStatus()).thenReturn("INACTIVE");
        when(branchRepository.findByIdAndOrganizationId(branchId, organizationId)).thenReturn(Optional.of(branch));
        var onboarding = approvedUnlockedOnboarding();
        when(onboardingRepository.findFirstByBranchIdAndStatusNotOrderByCreatedAtDesc(
                branchId, com.hms.modules.onboarding.entity.BranchOnboarding.STATUS_CANCELLED))
                .thenReturn(Optional.of(onboarding));
        User user = new User();
        user.setId(userId);
        when(userService.createUser(eq(organizationId), any(), any(), any(), eq("admin@example.com"),
                any(), any(), eq("ACTIVE"), any(), eq(false))).thenReturn(user);
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(roleProvisioner.ensureRole(organizationId, "HOSPITAL_ADMIN")).thenReturn(role);

        InvitationAcceptResponse response = tenantBoundService(organizationId).accept(new InvitationAcceptRequest(
                "raw-token", "admin@example.com", "Admin", null, "User", null, "Secret123!"), HOSPITAL_HOST);

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.roleCode()).isEqualTo("HOSPITAL_ADMIN");
        assertThat(onboarding.getInvitationId()).isEqualTo(invitationId);
        assertThat(onboarding.getAdminEmail()).isEqualTo("admin@example.com");
        assertThat(onboarding.getStatus())
                .isEqualTo(com.hms.modules.onboarding.entity.BranchOnboarding.STATUS_ACCEPTED);
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_ACCEPTED);
        verify(onboardingRepository).save(onboarding);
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

        assertThatThrownBy(() -> tenantBoundService(organizationId).accept(new InvitationAcceptRequest(
                "raw-token", "someone-else@example.com", "Jane", null, "Doe", null, "Secret123!"), HOSPITAL_HOST))
                .isInstanceOf(BusinessValidationException.class);
        verify(userService, never()).createUser(any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void acceptRejectsExpiredInvitation() throws NoSuchMethodException {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        invitation.setExpiresAt(Instant.now().minusSeconds(60));
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> tenantBoundService(organizationId).accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!"), HOSPITAL_HOST))
                .isInstanceOf(BusinessValidationException.class);
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_EXPIRED);
        verify(repository).save(invitation);
        Class<?>[] rollbackExceptions = HospitalOwnerInvitationService.class
                .getMethod("accept", InvitationAcceptRequest.class, String.class)
                .getAnnotation(Transactional.class).noRollbackFor();
        assertThat(rollbackExceptions).hasSize(1);
        assertThat(rollbackExceptions[0].getSimpleName()).isEqualTo("InvitationExpiredException");
    }

    @Test
    void resendRequiresOrganizationScopeForOwnerIssuedInvitations() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(
                organizationId, "owner@example.com", "HOSPITAL_OWNER", null);
        when(repository.findById(invitation.getId())).thenReturn(Optional.of(invitation));
        when(authorization.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        doThrow(new UnauthorizedException("ORGANIZATION_ACCESS_DENIED", "Not authorized"))
                .when(authorization).requireOrganizationMatch(organizationId);

        assertThatThrownBy(() -> service.resend(invitation.getId()))
                .isInstanceOf(UnauthorizedException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void acceptRejectsAlreadyAcceptedInvitation() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        invitation.setStatus(HospitalOwnerInvitation.STATUS_ACCEPTED);
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> tenantBoundService(organizationId).accept(new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!"), HOSPITAL_HOST))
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

        InvitationValidateResponse response = tenantBoundService(organizationId).validate("raw-token", HOSPITAL_HOST);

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

        InvitationValidateResponse response = tenantBoundService(organizationId).validate("raw-token", HOSPITAL_HOST);

        assertThat(response.valid()).isFalse();
        assertThat(invitation.getStatus()).isEqualTo(HospitalOwnerInvitation.STATUS_EXPIRED);
    }

    @Test
    void validateRejectsTokenOnAnotherTenantHost() {
        UUID invitationOrganization = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(invitationOrganization, "owner@example.com", null, null);
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(invitation));
        when(tenantHostResolver.classify("other.lvh.me"))
                .thenReturn(new HostResolution(HostType.TENANT, "other.lvh.me", UUID.randomUUID()));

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
        when(tenantHostResolver.classify("other.lvh.me"))
                .thenReturn(new HostResolution(HostType.TENANT, "other.lvh.me", UUID.randomUUID()));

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

    @Test
    void invitationHostnameMustBeAnActiveMatchingTenant() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(invitation));
        HospitalOwnerInvitationService tenantBound = tenantBoundService(organizationId);
        assertThat(tenantBound.validate("raw-token", HOSPITAL_HOST).valid()).isTrue();

        String[] rejectedHosts = { "hms.com", "admin.hms.com", "unknown.hms.com",
                "branch.citycare.hms.com", "bad..hms.com" };
        HostType[] rejectedTypes = { HostType.PLATFORM, HostType.RESERVED, HostType.UNKNOWN,
                HostType.UNKNOWN, HostType.UNKNOWN };
        for (int i = 0; i < rejectedHosts.length; i++) {
            String host = rejectedHosts[i];
            when(tenantHostResolver.classify(host)).thenReturn(new HostResolution(rejectedTypes[i], host, null));
            assertThatThrownBy(() -> tenantBound.validate("raw-token", host))
                    .isInstanceOf(UnauthorizedException.class);
        }

        when(tenantHostResolver.classify("apollo.hms.com"))
                .thenReturn(new HostResolution(HostType.TENANT, "apollo.hms.com", UUID.randomUUID()));
        assertThatThrownBy(() -> tenantBound.validate("raw-token", "apollo.hms.com"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void invitationHostAndResolverAreRequiredIncludingConvenienceOverloads() {
        UUID organizationId = UUID.randomUUID();
        HospitalOwnerInvitation invitation = pendingInvitation(organizationId, "owner@example.com", null, null);
        when(repository.findByTokenHash(any())).thenReturn(Optional.of(invitation));
        when(repository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(invitation));
        InvitationAcceptRequest request = new InvitationAcceptRequest(
                "raw-token", "owner@example.com", "Jane", null, "Doe", null, "Secret123!");
        HospitalOwnerInvitationService tenantBound = tenantBoundService(organizationId);

        assertThatThrownBy(() -> service.validate("raw-token")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.validate("raw-token", HOSPITAL_HOST)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.accept(request)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.accept(request, null)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> tenantBound.validate("raw-token", null)).isInstanceOf(UnauthorizedException.class);
    }

    private HospitalOwnerInvitationService tenantBoundService(UUID organizationId) {
        lenient().when(tenantHostResolver.classify(HOSPITAL_HOST))
                .thenReturn(new HostResolution(HostType.TENANT, HOSPITAL_HOST, organizationId));
        return new HospitalOwnerInvitationService(
                repository, organizationRepository, branchRepository, userRepository, null,
                access, authorization, notificationPublisher, auditService,
                userService, roleProvisioner, 72L,
                "https://{slug}.hms.com/accept-invitation?token=__TOKEN__",
                "https://{slug}.hms.com/login", tenantHostResolver, onboardingRepository, invitationTokenService);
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

    private static com.hms.modules.onboarding.entity.BranchOnboarding approvedUnlockedOnboarding() {
        var onboarding = new com.hms.modules.onboarding.entity.BranchOnboarding();
        onboarding.setStatus(com.hms.modules.onboarding.entity.BranchOnboarding.STATUS_APPROVED);
        onboarding.setOnboardingStatus("IN_PROGRESS");
        onboarding.setClientInterestStatus("INTERESTED");
        onboarding.setReviewedAt(Instant.now());
        return onboarding;
    }
}
