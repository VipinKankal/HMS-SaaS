package com.hms.security.rbac;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.dto.request.RolePermissionUpdateRequest;
import com.hms.security.rbac.dto.request.RoleRequest;
import com.hms.security.rbac.dto.request.UserRoleAssignmentRequest;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.RolePermission;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.security.rbac.service.RoleService;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import com.hms.security.rbac.service.UserRoleService;
class RbacSecurityTest {
    final AuthorizationService auth = new AuthorizationService();
    final RoleRepository roles = mock(RoleRepository.class);
    final PermissionRepository permissions = mock(PermissionRepository.class);
    final RolePermissionRepository links = mock(RolePermissionRepository.class);
    final UserRoleRepository assignments = mock(UserRoleRepository.class);
    final com.hms.modules.user.repository.UserRepository users = mock(com.hms.modules.user.repository.UserRepository.class);
    final com.hms.modules.audit.service.AuditService audit = mock(com.hms.modules.audit.service.AuditService.class);
    final RoleService service = new RoleService(roles, permissions, links, assignments, audit, auth);
    final UUID organization = UUID.randomUUID();
    void authenticate(Set<String> grants) {
        var user = new AuthenticatedUser(UUID.randomUUID(), organization, UUID.randomUUID(), Set.of("HOSPITAL_ADMIN"), grants, 0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
    void authenticate(String role, Set<String> grants) {
        var user = new AuthenticatedUser(UUID.randomUUID(), organization, UUID.randomUUID(), Set.of(role), grants, 0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void roleAssignmentRequiresDedicatedPermissionBeforeRepositoryAccess() {
        authenticate(Set.of("PATIENT_VIEW"));
        var service = new UserRoleService(users, roles, assignments, auth, audit, mock(RolePermissionRepository.class), mock(PermissionRepository.class));
        assertThatThrownBy(() -> service.assign(UUID.randomUUID(), new UserRoleAssignmentRequest(UUID.randomUUID(), null)))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(users, roles, assignments);
    }
    @Test void tenantAdministratorCannotCreateSuperAdminRole() {
        authenticate(Set.of("ROLE_CREATE"));
        assertThatThrownBy(() -> service.create(new RoleRequest(organization, "SUPER_ADMIN", "Escalation", null, "ORGANIZATION", "ACTIVE")))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(roles);
    }
    @Test void permissionReplacementCannotGrantPermissionsCallerDoesNotHold() {
        authenticate(Set.of("ROLE_ASSIGN"));
        UUID id = UUID.randomUUID(); Role role = new Role(); role.setId(id); role.setOrganizationId(organization); role.setSystemRole(false);
        Permission permission = new Permission(); permission.setId(UUID.randomUUID()); permission.setCode("PATIENT_REFUND_CREATE");
        when(roles.findById(id)).thenReturn(Optional.of(role));
        when(permissions.findByCodeIn(any())).thenReturn(List.of(permission));
        assertThatThrownBy(() -> service.replacePermissions(id, new RolePermissionUpdateRequest(List.of(permission.getCode()))))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(links);
    }
    @Test void roleLookupRejectsForeignOrganization() {
        authenticate(Set.of("ROLE_VIEW")); UUID id = UUID.randomUUID(); Role role = new Role(); role.setOrganizationId(UUID.randomUUID());
        when(roles.findById(id)).thenReturn(Optional.of(role));
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(AuthorizationException.class);
    }

    @Test void bedTransferPermissionIsProvisionedOnlyForApprovedHospitalRoles() {
        assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_ADMIN"))
                .contains("IPD_BED_TRANSFER");
        assertThat(TenantRoleProvisioner.permissionCodesFor("RECEPTIONIST"))
                .contains("IPD_BED_TRANSFER");
        assertThat(TenantRoleProvisioner.permissionCodesFor("HOSPITAL_OWNER"))
                .doesNotContain("IPD_BED_TRANSFER");
        assertThat(TenantRoleProvisioner.permissionCodesFor("DOCTOR"))
                .doesNotContain("IPD_BED_TRANSFER");
    }

    @Test void ownerAndDoctorWithoutTransferPermissionAreDeniedButSuperAdminBypassRemains() {
        for (String role : List.of("HOSPITAL_OWNER", "DOCTOR")) {
            authenticate(role, Set.of());
            assertThatThrownBy(() -> auth.requirePermission("IPD_BED_TRANSFER"))
                    .isInstanceOf(AuthorizationException.class);
        }

        for (String role : List.of("HOSPITAL_ADMIN", "RECEPTIONIST")) {
            authenticate(role, Set.of("IPD_BED_TRANSFER"));
            assertThatCode(() -> auth.requirePermission("IPD_BED_TRANSFER")).doesNotThrowAnyException();
        }

        authenticate("SUPER_ADMIN", Set.of());
        assertThatCode(() -> auth.requirePermission("IPD_BED_TRANSFER")).doesNotThrowAnyException();
    }

    @Test void assigningExistingRoleCannotGrantPermissionsCallerDoesNotHold() {
        authenticate(Set.of("ROLE_ASSIGN"));
        UUID userId = UUID.randomUUID(), roleId = UUID.randomUUID(), permissionId = UUID.randomUUID();
        var user = mock(com.hms.modules.user.entity.User.class);
        when(user.getOrganizationId()).thenReturn(organization);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        Role role = new Role(); role.setId(roleId); role.setOrganizationId(organization); role.setStatus("ACTIVE");
        when(roles.findById(roleId)).thenReturn(Optional.of(role));
        RolePermission link = new RolePermission(); link.setPermissionId(permissionId);
        when(links.findByRoleId(roleId)).thenReturn(List.of(link));
        Permission permission = new Permission(); permission.setId(permissionId); permission.setStatus("ACTIVE"); permission.setCode("PATIENT_REFUND_CREATE");
        when(permissions.findAllById(List.of(permissionId))).thenReturn(List.of(permission));
        var assignmentsService = new UserRoleService(users, roles, assignments, auth, audit, links, permissions);
        assertThatThrownBy(() -> assignmentsService.assign(userId, new UserRoleAssignmentRequest(roleId, null)))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(assignments, audit);
    }
}
