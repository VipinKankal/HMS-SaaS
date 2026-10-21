package com.hms.modules.ipd;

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

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.WardRequest;
import com.hms.modules.ipd.dto.response.WardResponse;
import com.hms.modules.ipd.entity.Ward;
import com.hms.modules.ipd.repository.WardRepository;
import com.hms.modules.ipd.service.WardService;
@ExtendWith(MockitoExtension.class)
class WardServiceTest {

    @Mock
    private WardRepository repository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private WardService service;

    @Test
    void createPersistsWardWithTenantScope() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.existsByBranchIdAndCodeIgnoreCase(branchId, "ICU")).thenReturn(false);
        when(repository.save(any(Ward.class))).thenAnswer(invocation -> {
            Ward entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        WardResponse response = service.create(new WardRequest("Intensive Care", "ICU", "GENERAL", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.name()).isEqualTo("Intensive Care");
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.branchId()).isEqualTo(branchId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.createdAt()).isNotNull();
        verify(auditService).record(any());
    }

    @Test
    void createRejectsDuplicateCode() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.existsByBranchIdAndCodeIgnoreCase(branchId, "ICU")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new WardRequest("Intensive Care", "ICU", "GENERAL", null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("WARD_CODE_ALREADY_EXISTS"));
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("WARD_NOT_FOUND"));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        when(repository.findByStatus(eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, "ACTIVE", 0, 20);

        verify(repository).findByStatus(eq("ACTIVE"), any(Pageable.class));
    }
}
