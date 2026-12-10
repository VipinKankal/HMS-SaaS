package com.hms.modules.master;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.dto.request.DepartmentRequest;
import com.hms.modules.master.dto.request.DepartmentStatusRequest;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.entity.Department;
import com.hms.modules.master.repository.DepartmentRepository;
import com.hms.modules.master.service.DepartmentService;
import com.hms.modules.branch.repository.BranchRepository;
@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    @Mock
    private DepartmentRepository repository;

    @Mock
    private BranchRepository branchRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private DepartmentService service;

    @BeforeEach
    void defaultRolesToFalse() {
        org.mockito.Mockito.lenient().when(authorizationService.hasRole(any(String.class))).thenReturn(false);
    }

    @Test
    void createPersistsEntityWithTrustedTenantAndReturnsIdentity() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.existsByBranchIdAndCodeIgnoreCase(branchId, "CARD"))
                .thenReturn(false);
        when(repository.save(any(Department.class))).thenAnswer(invocation -> {
            Department entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        DepartmentResponse response = service.create(new DepartmentRequest(
                "Cardiology", "CARD", "Heart care", null));

        assertThat(response.id()).isNotNull();
        assertThat(response.code()).isEqualTo("CARD");
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.branchId()).isEqualTo(branchId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsDuplicateCodeWithinBranch() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.existsByBranchIdAndCodeIgnoreCase(branchId, "CARD"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(new DepartmentRequest("Cardiology", "CARD", null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("DEPARTMENT_CODE_CONFLICT"));
    }

    @Test
    void listRequiresBranchId() {
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(null);
        assertThatThrownBy(() -> service.list(null, null, 0, 20))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("BRANCH_ID_REQUIRED"));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByOrganizationIdAndBranchIdAndStatus(
                eq(organizationId), eq(branchId), eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(branchId, "ACTIVE", 0, 20);

        verify(repository).findByOrganizationIdAndBranchIdAndStatus(
                eq(organizationId), eq(branchId), eq("ACTIVE"), any(Pageable.class));
    }

    @Test
    void bookingOptionsUseTheAuthenticatedOrganizationAndBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Department department = new Department();
        department.setId(UUID.randomUUID());
        department.setOrganizationId(organizationId);
        department.setBranchId(branchId);
        department.setName("Cardiology");
        department.setStatus("ACTIVE");
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findBookingDepartments(organizationId, branchId)).thenReturn(List.of(department));
        when(repository.findDoctorStatusCounts(organizationId, branchId)).thenReturn(List.of());

        List<DepartmentResponse> response = service.bookingOptions();

        assertThat(response).hasSize(1);
        assertThat(response.get(0).id()).isEqualTo(department.getId());
        verify(repository).findBookingDepartments(organizationId, branchId);
    }

    @Test
    void deleteSoftDeletesBySettingInactiveStatus() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Department entity = new Department();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(UUID.randomUUID());
        entity.setCode("CARD");
        entity.setName("Cardiology");
        entity.setStatus("ACTIVE");
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Department.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DepartmentResponse response = service.delete(id);

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(entity.getStatus()).isEqualTo("INACTIVE");
        assertThat(entity.getUpdatedAt()).isNotNull();
        verify(authorizationService).requireOrganizationMatch(organizationId);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void changeStatusUpdatesEntityAndAudits() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Department entity = new Department();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(UUID.randomUUID());
        entity.setCode("CARD");
        entity.setName("Cardiology");
        entity.setStatus("ACTIVE");
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(Department.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DepartmentResponse response = service.changeStatus(id, new DepartmentStatusRequest("inactive"));

        assertThat(response.status()).isEqualTo("INACTIVE");
        assertThat(entity.getStatus()).isEqualTo("INACTIVE");
        verify(authorizationService).requireOrganizationMatch(organizationId);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void changeStatusRejectsUnsupportedStatus() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Department entity = new Department();
        entity.setId(id);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(UUID.randomUUID());
        entity.setCode("CARD");
        entity.setName("Cardiology");
        entity.setStatus("ACTIVE");
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(id)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.changeStatus(id, new DepartmentStatusRequest("DISABLED")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("DEPARTMENT_STATUS_INVALID"));
    }

    @Test
    void getThrowsDomainNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("DEPARTMENT_NOT_FOUND"));
    }

    @Test
    void unauthorizedRoleCannotListDepartments() {
        assertThatThrownBy(() -> service.list(UUID.randomUUID(), null, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void unauthorizedRoleCannotReadDepartmentDetails() {
        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).findById(any());
    }

    @Test
    void receptionistCannotListAnotherBranchDepartments() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(branchId);

        assertThatThrownBy(() -> service.list(UUID.randomUUID(), null, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void receptionistNeedsDepartmentViewPermission() {
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Permission denied"))
                .when(authorizationService).requirePermission("DEPARTMENT_VIEW");

        assertThatThrownBy(() -> service.list(UUID.randomUUID(), null, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).findByOrganizationIdAndBranchId(
                any(), any(), any(Pageable.class));
    }

    @Test
    void receptionistCannotReadDepartmentFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationIdAndBranchId(departmentId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(departmentId)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository).findByIdAndOrganizationIdAndBranchId(departmentId, organizationId, branchId);
    }

    @Test
    void departmentCreateRequiresDedicatedPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Permission denied"))
                .when(authorizationService).requirePermission("DEPARTMENT_CREATE");

        assertThatThrownBy(() -> service.create(new DepartmentRequest("Cardiology", "CARD", null, null)))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).save(any(Department.class));
    }

    @Test
    void ownerAndAdminMutationsUseAuthorizedRoles() {
        UUID organizationId = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        Department department = new Department();
        department.setId(departmentId);
        department.setOrganizationId(organizationId);
        department.setBranchId(UUID.randomUUID());
        department.setCode("CARD");
        department.setName("Cardiology");
        department.setStatus("ACTIVE");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.findByIdAndOrganizationId(departmentId, organizationId))
                .thenReturn(Optional.of(department));
        when(repository.save(any(Department.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DepartmentResponse response = service.update(departmentId,
                new DepartmentRequest("Cardiology Updated", "CARD", null, "ACTIVE"));

        assertThat(response.name()).isEqualTo("Cardiology Updated");
        verify(authorizationService).requirePermission("DEPARTMENT_UPDATE");
    }

    @Test
    void superAdminDepartmentDetailAndMutationRemainAvailable() {
        UUID organizationId = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        Department department = new Department();
        department.setId(departmentId);
        department.setOrganizationId(organizationId);
        department.setBranchId(UUID.randomUUID());
        department.setCode("CARD");
        department.setName("Cardiology");
        department.setStatus("ACTIVE");
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(departmentId)).thenReturn(Optional.of(department));
        when(repository.save(any(Department.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DepartmentResponse detail = service.get(departmentId);
        DepartmentResponse changed = service.changeStatus(
                departmentId, new DepartmentStatusRequest("INACTIVE"));

        assertThat(detail.id()).isEqualTo(departmentId);
        assertThat(changed.status()).isEqualTo("INACTIVE");
    }
}
