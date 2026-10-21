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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.repository.PermissionRepository;
import com.hms.security.rbac.service.PermissionService;
@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private PermissionRepository permissionRepository;

    @InjectMocks
    private PermissionService service;

    @Test
    void listUsesModuleAndStatusFilters() {
        when(permissionRepository.findByModuleAndStatus(eq("PATIENT"), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("PATIENT", null, "ACTIVE", 0, 20);

        verify(permissionRepository).findByModuleAndStatus(eq("PATIENT"), eq("ACTIVE"), any(Pageable.class));
    }

    @Test
    void listWithoutFiltersUsesUnfilteredPage() {
        when(permissionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, null, 0, 20);

        verify(permissionRepository).findAll(any(Pageable.class));
    }

    @Test
    void getReturnsPermission() {
        UUID permissionId = UUID.randomUUID();
        Permission permission = new Permission();
        permission.setId(permissionId);
        permission.setCode("PATIENT_VIEW");
        when(permissionRepository.findById(permissionId)).thenReturn(Optional.of(permission));

        PermissionResponse response = service.get(permissionId);

        assertThat(response.id()).isEqualTo(permissionId);
        assertThat(response.code()).isEqualTo("PATIENT_VIEW");
    }

    @Test
    void getThrowsWhenPermissionMissing() {
        UUID permissionId = UUID.randomUUID();
        when(permissionRepository.findById(permissionId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(permissionId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
