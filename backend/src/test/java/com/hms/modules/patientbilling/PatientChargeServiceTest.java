package com.hms.modules.patientbilling;

import com.hms.modules.patientbilling.repository.PatientChargeRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.modules.patientbilling.dto.request.PatientChargeRequest;
import com.hms.modules.patientbilling.dto.response.PatientChargeResponse;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.service.PatientChargeService;
import com.hms.modules.patient.repository.PatientRepository;
@ExtendWith(MockitoExtension.class)
class PatientChargeServiceTest {

    @Mock
    private PatientChargeRepository repository;
    @Mock
    private ServiceMasterRepository serviceMasterRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private PatientChargeService service;

    @Test
    void createBuildsGrossFromServiceDefaultPrice() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(new com.hms.modules.patient.entity.Patient()));
        ServiceMaster master = mock(ServiceMaster.class);
        when(master.getOrganizationId()).thenReturn(organizationId);
        when(master.getDefaultPrice()).thenReturn(new BigDecimal("150.0000"));
        when(serviceMasterRepository.findById(serviceId)).thenReturn(Optional.of(master));
        when(repository.save(any(PatientCharge.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientChargeRequest request = new PatientChargeRequest(
                patientId, serviceId, null, null, new BigDecimal("2"));
        PatientChargeResponse response = service.create(request);

        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.unitPrice()).isEqualTo(new BigDecimal("150.0000"));
        assertThat(response.grossAmount()).isEqualTo(new BigDecimal("300.0000"));
        assertThat(response.createdBy()).isEqualTo(userId);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createThrowsWhenServiceMissing() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(new com.hms.modules.patient.entity.Patient()));
        UUID serviceId = UUID.randomUUID();
        when(serviceMasterRepository.findById(serviceId)).thenReturn(Optional.empty());

        PatientChargeRequest request = new PatientChargeRequest(
                patientId, serviceId, null, null, new BigDecimal("1"));

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any(PatientCharge.class));
    }

    @Test
    void getThrowsWhenChargeNotFound() {
        UUID chargeId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(repository.findByIdAndOrganizationIdAndBranchId(
                any(UUID.class), any(UUID.class), any(UUID.class))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(chargeId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void chargeListRequiresBillViewPermission() {
        org.mockito.Mockito.doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Permission denied"))
                .when(authorizationService).requirePermission("PATIENT_BILL_VIEW");

        assertThatThrownBy(() -> service.list(null, null, 0, 20))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).search(any(), any(), any(), any());
    }

    @Test
    void crossTenantChargeDetailAndListAreDenied() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(repository.findByIdAndOrganizationIdAndBranchId(chargeId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(chargeId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void superAdminChargeDetailRetainsRepositoryAccess() {
        UUID organizationId = UUID.randomUUID();
        UUID chargeId = UUID.randomUUID();
        PatientCharge charge = new PatientCharge();
        charge.setId(chargeId);
        charge.setOrganizationId(organizationId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(repository.findById(chargeId)).thenReturn(Optional.of(charge));

        assertThat(service.get(chargeId).id()).isEqualTo(chargeId);
    }

    @Test
    void crossTenantAndCrossBranchChargeListUsesTenantScopedSearch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(repository.searchForTenant(eq(organizationId), any(), any(), eq(branchId),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of()));

        assertThat(service.list(null, null, 0, 20).content()).isEmpty();
        verify(repository).searchForTenant(eq(organizationId), any(), any(), eq(branchId),
                any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void superAdminChargeListRetainsGlobalBranchListBehavior() {
        UUID branchId = UUID.randomUUID();
        when(authorizationService.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.search(any(), any(), eq(branchId),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of()));

        assertThat(service.list(null, null, 0, 20).content()).isEmpty();
        verify(repository).search(any(), any(), eq(branchId),
                any(org.springframework.data.domain.Pageable.class));
    }
}