package com.hms.modules.master;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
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
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.dto.request.ServiceMasterRequest;
import com.hms.modules.master.dto.response.ServiceMasterResponse;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.master.service.ServiceMasterService;
@ExtendWith(MockitoExtension.class)
class ServiceMasterServiceTest {

    @Mock
    private ServiceMasterRepository repository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private ServiceMasterService service;

    @Test
    void createPersistsEntityWithTrustedTenantAndReturnsIdentity() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "CONSULT"))
                .thenReturn(false);
        when(repository.save(any(ServiceMaster.class))).thenAnswer(invocation -> {
            ServiceMaster entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        ServiceMasterResponse response = service.create(new ServiceMasterRequest(
                "CONSULT", "Consultation", "OPD consultation", "CONSULTATION",
                null, new BigDecimal("500.0000"), true, "GST18", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.code()).isEqualTo("CONSULT");
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.branchId()).isEqualTo(branchId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsDuplicateCodeWithinOrganization() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, "CONSULT"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(new ServiceMasterRequest(
                "CONSULT", "Consultation", null, null, null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("SERVICE_MASTER_CODE_CONFLICT"));
    }

    @Test
    void getThrowsDomainNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("SERVICE_MASTER_NOT_FOUND"));
    }

    @Test
    void listCombinesStatusAndDepartmentFilters() {
        UUID departmentId = UUID.randomUUID();
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(org);
        when(authorizationService.requireBranchId()).thenReturn(branch);
        when(repository.search(eq(org), eq(branch), eq("ACTIVE"), eq(departmentId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", departmentId, 0, 20);

        verify(repository).search(eq(org), eq(branch), eq("ACTIVE"), eq(departmentId), any(Pageable.class));
    }

    @Test
    void listWithoutFiltersDelegatesToFindAll() {
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(org);
        when(authorizationService.requireBranchId()).thenReturn(branch);
        when(repository.search(eq(org), eq(branch), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, 0, 20);

        verify(repository).search(eq(org), eq(branch), eq(null), eq(null), any(Pageable.class));
    }

    @Test
    void updateRejectsCodeChange() {
        UUID id = UUID.randomUUID(), org = UUID.randomUUID(), branch = UUID.randomUUID();
        ServiceMaster entity = new ServiceMaster();
        entity.setId(id);
        entity.setOrganizationId(org);
        entity.setBranchId(branch);
        entity.setCode("LAB001");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(authorizationService.requireBranchId()).thenReturn(branch);

        assertThatThrownBy(() -> service.update(id, new ServiceMasterRequest(
                "LAB002", "CBC", null, "LAB", null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(error -> assertThat(((ConflictException) error).getCode())
                        .isEqualTo("SERVICE_CODE_IMMUTABLE"));
    }

    @Test
    void getRejectsOtherBranch() {
        UUID id = UUID.randomUUID(), org = UUID.randomUUID();
        ServiceMaster entity = new ServiceMaster();
        entity.setId(id);
        entity.setOrganizationId(org);
        entity.setBranchId(UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(AuthorizationException.class);
    }
}
