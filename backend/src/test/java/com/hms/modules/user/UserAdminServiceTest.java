package com.hms.modules.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.modules.user.dto.request.ResetPasswordRequest;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.security.TenantAdministrationAccessService;
import com.hms.modules.master.repository.DepartmentRepository;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.modules.user.dto.request.UserCreateRequest;
import com.hms.modules.user.dto.request.UserStatusRequest;
import com.hms.modules.user.dto.request.UserUpdateRequest;
import com.hms.modules.user.dto.response.UserResponse;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserDepartmentRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserAdminService;
import com.hms.modules.user.service.UserService;
import com.hms.modules.auth.service.EmailChangeService;
@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserService userService;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private UserRoleRepository userRoleRepository;

    @Mock
    private UserBranchRepository userBranchRepository;

    @Mock
    private UserDepartmentRepository userDepartmentRepository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private TenantAdministrationAccessService access;

    @Mock
    private TenantRoleProvisioner roleProvisioner;

    @Mock
    private AuditService auditService;

    @Mock
    private com.hms.modules.user.service.RefreshTokenService refreshTokenService;

    @Mock
    private EmailChangeService emailChangeService;

    @InjectMocks
    private UserAdminService service;

    @BeforeEach
    void stubResolutionDefaults() {
        lenient().when(userRoleRepository.findByUserIdAndStatus(any(UUID.class), any(String.class)))
                .thenReturn(List.of());
        lenient().when(userBranchRepository.findByUserIdAndStatus(any(UUID.class), any(String.class)))
                .thenReturn(List.of());
    }

    @Test
    void createDelegatesToUserServiceAndReturnsSummary() {        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail("jane@example.com");
        user.setStatus("ACTIVE");
        when(userService.createUser(eq(organizationId), eq("Jane"), isNull(), eq("Doe"),
                eq("jane@example.com"), isNull(), isNull(), isNull(), eq("secret123"), eq(false)))
                .thenReturn(user);

        UserResponse response = service.create(new UserCreateRequest(organizationId, "Jane", null, "Doe",
                "jane@example.com", null, null, null, "secret123", null, null, null));

        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.email()).isEqualTo("jane@example.com");
        assertThat(response.roles()).isEmpty();
        assertThat(response.branches()).isEmpty();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void hospitalAdminCreatesStaffAssignedToOwnBranchAndRole() {
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        when(authorizationService.hasRole("HOSPITAL_ADMIN")).thenReturn(true);
        when(authorizationService.currentUserId()).thenReturn(adminId);
        when(userBranchRepository.findByUserIdAndStatus(adminId, "ACTIVE"))
                .thenReturn(List.of(branch(branchId)));
        when(branchRepository.findByIdAndOrganizationId(branchId, organizationId))
                .thenReturn(Optional.of(new com.hms.modules.branch.entity.Branch()));
        when(userService.createUser(eq(organizationId), eq("Sam"), isNull(), eq("Nurse"),
                eq("sam@example.com"), isNull(), isNull(), isNull(), eq("secret123"), eq(false)))
                .thenReturn(user);
        Role role = new Role();
        role.setId(roleId);
        role.setCode("DOCTOR");
        when(roleProvisioner.ensureRole(organizationId, "DOCTOR")).thenReturn(role);

        UserResponse response = service.create(new UserCreateRequest(organizationId, "Sam", null, "Nurse",
                "sam@example.com", null, null, null, "secret123", null, "DOCTOR", branchId));

        assertThat(response.id()).isEqualTo(userId);
        verify(roleProvisioner).ensureRoleAssignment(userId, organizationId, roleId, null, adminId);
        verify(roleProvisioner).ensureBranchAssignment(userId, organizationId, branchId, adminId);
    }

    @Test
    void hospitalAdminCannotCreateStaffOutsideOwnBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID ownBranch = UUID.randomUUID();
        UUID otherBranch = UUID.randomUUID();
        when(authorizationService.hasRole("HOSPITAL_ADMIN")).thenReturn(true);
        when(authorizationService.currentUserId()).thenReturn(adminId);
        when(userBranchRepository.findByUserIdAndStatus(adminId, "ACTIVE"))
                .thenReturn(List.of(branch(ownBranch)));

        assertThatThrownBy(() -> service.create(new UserCreateRequest(organizationId, "Sam", null, "Nurse",
                "sam@example.com", null, null, null, "secret123", null, "DOCTOR", otherBranch)))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(userService, never()).createUser(any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void staffCreationRejectsPrivilegedRole() {
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.hasRole("HOSPITAL_ADMIN")).thenReturn(true);
        when(authorizationService.currentUserId()).thenReturn(adminId);
        when(userBranchRepository.findByUserIdAndStatus(adminId, "ACTIVE"))
                .thenReturn(List.of(branch(branchId)));
        when(branchRepository.findByIdAndOrganizationId(branchId, organizationId))
                .thenReturn(Optional.of(new com.hms.modules.branch.entity.Branch()));

        assertThatThrownBy(() -> service.create(new UserCreateRequest(organizationId, "Sam", null, "Nurse",
                "sam@example.com", null, null, null, "secret123", null, "HOSPITAL_ADMIN", branchId)))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(userService, never()).createUser(any(), any(), any(), any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    private static UserBranch branch(UUID branchId) {
        UserBranch assignment = new UserBranch();
        assignment.setBranchId(branchId);
        return assignment;
    }

    @Test
    void getThrowsWhenUserMissing() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateRejectsEmailAlreadyUsedInOrganization() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        user.setEmail("old@example.com");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        UUID adminId = UUID.randomUUID();
        when(authorizationService.currentUserId()).thenReturn(adminId);
        when(authorizationService.currentUser()).thenReturn(new com.hms.security.AuthenticatedUser(
                adminId, organizationId, null, java.util.Set.of("HOSPITAL_ADMIN"), java.util.Set.of(), 1));
        doThrow(new ConflictException("USER_EMAIL_EXISTS", "A user with this email already exists"))
                .when(emailChangeService).requestForAdmin(eq(userId), eq(organizationId), any(),
                        any(), eq("new@example.com"), eq("USER_ADMIN"));

        assertThatThrownBy(() -> service.update(userId,
                new UserUpdateRequest("Jane", null, "Doe", "new@example.com", null, null)))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void changeStatusRejectsUnsupportedValue() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.changeStatus(userId, new UserStatusRequest("BOGUS")))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void changeStatusActivatesUser() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        user.setStatus("INACTIVE");
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = service.changeStatus(userId, new UserStatusRequest("active"));

        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(userRepository).save(user);
    }

    @Test
    void resetPasswordDelegatesToUserService() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));

        service.resetPassword(userId, new ResetPasswordRequest("brandNew123", true));

        verify(userService).setPassword(userId, "brandNew123", true);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void assignBranchCreatesAssignment() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(branchRepository.existsById(branchId)).thenReturn(true);
        when(userBranchRepository.existsByUserIdAndBranchIdAndStatus(userId, branchId, "ACTIVE")).thenReturn(false);
        when(authorizationService.currentUserId()).thenReturn(adminId);
        when(userBranchRepository.save(any(UserBranch.class))).thenAnswer(invocation -> {
            UserBranch entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        UserResponse response = service.assignBranch(userId, branchId);

        assertThat(response.id()).isEqualTo(userId);
        verify(userBranchRepository).save(any(UserBranch.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void assignBranchRejectsDuplicate() {
        UUID userId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(branchRepository.existsById(branchId)).thenReturn(true);
        when(userBranchRepository.existsByUserIdAndBranchIdAndStatus(userId, branchId, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.assignBranch(userId, branchId))
                .isInstanceOf(ConflictException.class);
        verify(userBranchRepository, never()).save(any(UserBranch.class));
    }

    @Test
    void assignDepartmentRejectsMissingDepartment() {
        UUID userId = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(departmentRepository.existsById(departmentId)).thenReturn(false);

        assertThatThrownBy(() -> service.assignDepartment(userId, departmentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void removeDepartmentThrowsWhenAssignmentMissing() {
        UUID userId = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userDepartmentRepository.findFirstByUserIdAndDepartmentId(userId, departmentId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.removeDepartment(userId, departmentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void unlockAccountClearsLockAndAudits() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        service.unlockAccount(userId);

        verify(userService).unlockAccount(userId);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void unlockAccountRejectsCrossOrganizationUser() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        doThrow(new com.hms.common.exception.AuthorizationException("ORGANIZATION_ACCESS_DENIED", "cross org"))
                .when(access).requireOrganization(organizationId);

        assertThatThrownBy(() -> service.unlockAccount(userId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(userService, never()).unlockAccount(any());
    }

    @Test
    void getRejectsMissingUserViewPermission() {
        UUID userId = UUID.randomUUID();
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Missing USER_VIEW"))
                .when(access).permission("USER_VIEW");

        assertThatThrownBy(() -> service.get(userId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(userRepository, never()).findById(any(UUID.class));
    }

    @Test
    void getRejectsUserFromAnotherOrganization() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        doThrow(new com.hms.common.exception.AuthorizationException("ORGANIZATION_ACCESS_DENIED", "cross org"))
                .when(access).requireOrganization(organizationId);

        assertThatThrownBy(() -> service.get(userId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void resetPasswordRejectsCrossOrganizationUser() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        doThrow(new com.hms.common.exception.AuthorizationException("ORGANIZATION_ACCESS_DENIED", "cross org"))
                .when(access).requireOrganization(organizationId);

        assertThatThrownBy(() -> service.resetPassword(userId, new ResetPasswordRequest("brandNew123", true)))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(userService, never()).setPassword(any(), any(), anyBoolean());
    }

    @Test
    void changeStatusToInactiveRequiresUserDisablePermission() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(UUID.randomUUID());
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Missing USER_DISABLE"))
                .when(access).permission("USER_DISABLE");

        assertThatThrownBy(() -> service.changeStatus(userId, new UserStatusRequest("INACTIVE")))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(userRepository, never()).save(any(User.class));
    }
}
