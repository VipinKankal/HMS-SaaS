package com.hms.security.rbac;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.rbac.dto.request.RolePermissionUpdateRequest;
import com.hms.security.rbac.dto.request.RoleRequest;
import com.hms.security.rbac.dto.response.RolePermissionsResponse;
import com.hms.security.rbac.dto.response.RoleResponse;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.entity.Role;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.repository.RolePermissionRepository;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.security.rbac.service.RoleService;
@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PermissionRepository permissionRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @Mock
    private UserRoleRepository userRoleRepository;

    @Mock
    private AuditService auditService;
    @Mock private com.hms.security.AuthorizationService authorization;

    @InjectMocks
    private RoleService service;

    @Test
    void createPersistsRoleAndDefaultsActive() {
        UUID organizationId = UUID.randomUUID();
        when(roleRepository.existsByOrganizationIdAndCode(organizationId, "DOCTOR")).thenReturn(false);
        when(roleRepository.save(any(Role.class))).thenAnswer(invocation -> {
            Role entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        RoleResponse response = service.create(
                new RoleRequest(null, organizationId, "DOCTOR", "Doctor", "desc", "ORGANIZATION", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.code()).isEqualTo("DOCTOR");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.systemRole()).isFalse();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsDuplicateCode() {
        UUID organizationId = UUID.randomUUID();
        when(roleRepository.existsByOrganizationIdAndCode(organizationId, "DOCTOR")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new RoleRequest(null, organizationId, "DOCTOR", "Doctor", null, "ORGANIZATION", null)))
                .isInstanceOf(ConflictException.class);
        verify(roleRepository, never()).save(any(Role.class));
    }

    @Test
    void getThrowsWhenRoleMissing() {
        UUID roleId = UUID.randomUUID();
        when(roleRepository.findById(roleId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(roleId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateRejectsSystemRole() {
        UUID roleId = UUID.randomUUID();
        Role role = new Role();
        role.setId(roleId);
        role.setSystemRole(true);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.update(roleId,
                new RoleRequest(null, UUID.randomUUID(), "X", "X", null, "GLOBAL", null)))
                .isInstanceOf(BusinessRuleException.class);
        verify(roleRepository, never()).save(any(Role.class));
    }

    @Test
    void deleteRejectsSystemRole() {
        UUID roleId = UUID.randomUUID();
        Role role = new Role();
        role.setId(roleId);
        role.setSystemRole(true);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));

        assertThatThrownBy(() -> service.delete(roleId))
                .isInstanceOf(BusinessRuleException.class);
        verify(roleRepository, never()).delete(any(Role.class));
    }

    @Test
    void replacePermissionsRejectsUnknownCode() {
        UUID roleId = UUID.randomUUID();
        Role role = new Role();
        role.setId(roleId);
        role.setSystemRole(false);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        Permission view = new Permission();
        view.setId(UUID.randomUUID());
        view.setCode("PATIENT_VIEW");
        when(permissionRepository.findByCodeIn(any())).thenReturn(List.of(view));

        assertThatThrownBy(() -> service.replacePermissions(roleId,
                new RolePermissionUpdateRequest(List.of("PATIENT_VIEW", "UNKNOWN_CODE"))))
                .isInstanceOf(BusinessValidationException.class);
        verify(rolePermissionRepository, never()).deleteByRoleId(any(UUID.class));
    }

    @Test
    void replacePermissionsReplacesExistingSet() {
        UUID roleId = UUID.randomUUID();
        Role role = new Role();
        role.setId(roleId);
        role.setSystemRole(false);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        Permission create = new Permission();
        create.setId(UUID.randomUUID());
        create.setCode("PATIENT_CREATE");
        Permission view = new Permission();
        view.setId(UUID.randomUUID());
        view.setCode("PATIENT_VIEW");
        when(permissionRepository.findByCodeIn(any())).thenReturn(List.of(view, create));

        RolePermissionsResponse response = service.replacePermissions(roleId,
                new RolePermissionUpdateRequest(List.of("PATIENT_VIEW", "PATIENT_CREATE")));

        assertThat(response.roleId()).isEqualTo(roleId);
        assertThat(response.codes()).containsExactly("PATIENT_CREATE", "PATIENT_VIEW");
        verify(rolePermissionRepository).deleteByRoleId(roleId);
        verify(rolePermissionRepository).saveAll(any());
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void listUsesOrganizationAndStatusFilters() {
        UUID organizationId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(roleRepository.findByOrganizationIdAndStatus(eq(organizationId), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(organizationId, "ACTIVE", 0, 20);

        verify(roleRepository).findByOrganizationIdAndStatus(eq(organizationId), eq("ACTIVE"), any(Pageable.class));
    }
}
