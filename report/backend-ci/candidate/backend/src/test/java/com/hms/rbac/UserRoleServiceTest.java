package com.hms.security.rbac;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.dto.request.UserRoleAssignmentRequest;
import com.hms.security.rbac.dto.response.UserRoleResponse;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.security.rbac.service.UserRoleService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
@ExtendWith(MockitoExtension.class)
class UserRoleServiceTest {
    @Mock private RolePermissionRepository rolePermissions;
    @Mock private PermissionRepository permissions;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private UserRoleRepository userRoleRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private UserRoleService service;

    @Test
    void assignCreatesActiveAssignmentInUserOrganization() {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        User user = mock(User.class);
        when(user.getOrganizationId()).thenReturn(organizationId);
        Role role = new Role();
        role.setStatus("ACTIVE");
        role.setId(roleId);
        role.setOrganizationId(organizationId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRoleRepository.existsByUserIdAndRoleIdAndStatus(userId, roleId, "ACTIVE")).thenReturn(false);
        when(authorizationService.currentUserId()).thenReturn(adminId);
        when(userRoleRepository.save(any(UserRole.class))).thenAnswer(invocation -> {
            UserRole entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        UserRoleResponse response = service.assign(userId, new UserRoleAssignmentRequest(roleId, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.roleId()).isEqualTo(roleId);
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void assignRejectsRoleFromDifferentOrganization() {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        User user = mock(User.class);
        when(user.getOrganizationId()).thenReturn(UUID.randomUUID());
        Role role = new Role();
        role.setStatus("ACTIVE");
        role.setId(roleId);
        role.setOrganizationId(UUID.randomUUID());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.assign(userId, new UserRoleAssignmentRequest(roleId, null)))
                .isInstanceOf(BusinessValidationException.class);
        verify(userRoleRepository, never()).save(any(UserRole.class));
    }

    @Test
    void assignRejectsDuplicateActiveAssignment() {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = mock(User.class);
        when(user.getOrganizationId()).thenReturn(organizationId);
        Role role = new Role();
        role.setStatus("ACTIVE");
        role.setId(roleId);
        role.setOrganizationId(organizationId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRoleRepository.existsByUserIdAndRoleIdAndStatus(userId, roleId, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.assign(userId, new UserRoleAssignmentRequest(roleId, null)))
                .isInstanceOf(ConflictException.class);
        verify(userRoleRepository, never()).save(any(UserRole.class));
    }

    @Test
    void removeDeletesActiveAssignment() {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        User user = mock(User.class);
        Role role = new Role();
        role.setId(roleId);
        UserRole assignment = new UserRole();
        assignment.setId(UUID.randomUUID());
        assignment.setUserId(userId);
        assignment.setRoleId(roleId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId, roleId, "ACTIVE"))
                .thenReturn(Optional.of(assignment));

        service.remove(userId, roleId);

        verify(userRoleRepository).delete(assignment);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void removeThrowsWhenAssignmentMissing() {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        User user = mock(User.class);
        Role role = new Role();
        role.setId(roleId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRoleRepository.findFirstByUserIdAndRoleIdAndStatus(userId, roleId, "ACTIVE"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(userId, roleId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
