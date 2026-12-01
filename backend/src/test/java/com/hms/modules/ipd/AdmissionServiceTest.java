package com.hms.modules.ipd;

import com.hms.modules.ipd.policy.AdmissionStateTransitionPolicy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.AdmissionTypeRepository;
import com.hms.modules.ipd.service.AdmissionService;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.repository.PatientRepository;
@ExtendWith(MockitoExtension.class)
class AdmissionServiceTest {

    @Mock
    private AdmissionRepository repository;

    @Mock
    private AdmissionTypeRepository admissionTypeRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private BedAssignmentService bedAssignmentService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private NumberingService numberingService;

    private AdmissionService service;

    @BeforeEach
    void setUp() {
        service = new AdmissionService(repository, admissionTypeRepository, patientRepository, bedAssignmentService,
                new AdmissionStateTransitionPolicy(), authorizationService, auditService, numberingService,
                org.mockito.Mockito.mock(com.hms.modules.ipd.service.IpdTariffSnapshots.class));
    }

    @Test
    void createGeneratesNumberAndAdmitsPatient() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(numberingService.next("ADMISSION", organizationId, branchId, "ADM-")).thenReturn("ADM-000001");
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        AdmissionResponse response = service.create(new AdmissionRequest(
                patientId, null, null, null, "Observation"));

        assertThat(response.id()).isNotNull();
        assertThat(response.admissionNumber()).isEqualTo("ADM-000001");
        assertThat(response.status()).isEqualTo("ADMITTED");
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.admittedAt()).isNotNull();
        verify(auditService).record(any());
    }

    @Test
    void createAssignsInitialBedWhenProvided() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(numberingService.next("ADMISSION", organizationId, branchId, "ADM-")).thenReturn("ADM-000002");
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        service.create(new AdmissionRequest(patientId, null, null, bedId, null));

        verify(bedAssignmentService).assignBedAt(any(UUID.class), any(BedAssignmentRequest.class), any(java.time.Instant.class));
    }

    @Test
    void receptionistAdmissionRequiresBedSelection() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), null, null, null, "Observation")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("BED_ID_REQUIRED"));
    }

    @Test
    void createThrowsWhenAdmissionTypeMissing() {
        UUID admissionTypeId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(admissionTypeRepository.existsByIdAndOrganizationId(admissionTypeId, organizationId)).thenReturn(false);

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), admissionTypeId, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_NOT_FOUND"));
    }

    @Test
    void changeStatusCancelsAdmissionAndReleasesBed() {
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        admission.setOrganizationId(organizationId);
        admission.setBranchId(branchId);
        admission.setStatus("ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(admission));
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AdmissionResponse response = service.changeStatus(id, "CANCELLED");

        assertThat(response.status()).isEqualTo("CANCELLED");
        assertThat(response.dischargeAt()).isNull();
        verify(bedAssignmentService).releaseActiveBedAt(eq(id), any(String.class), any(java.time.Instant.class));
        verify(authorizationService).requirePermission("IPD_ADMISSION_UPDATE");
    }

    @Test
    void changeStatusRequiresDischargeWorkflowForDischargedState() {
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        admission.setOrganizationId(organizationId);
        admission.setBranchId(branchId);
        admission.setStatus("ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.changeStatus(id, "DISCHARGED"))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("DISCHARGE_WORKFLOW_REQUIRED"));

        verify(authorizationService).requirePermission("IPD_DISCHARGE");
        org.mockito.Mockito.verifyNoInteractions(bedAssignmentService);
    }

    @Test
    void changeStatusRequiresAdmissionUpdatePermission() {
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        admission.setOrganizationId(organizationId);
        admission.setBranchId(branchId);
        admission.setStatus("ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(admission));
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requirePermission("IPD_ADMISSION_UPDATE");

        assertThatThrownBy(() -> service.changeStatus(id, "CANCELLED"))
                .isInstanceOf(AuthorizationException.class);

        verify(repository, never()).save(any(Admission.class));
        org.mockito.Mockito.verifyNoInteractions(bedAssignmentService);
    }

    @Test
    void changeStatusRejectsInvalidTransition() {
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        admission.setOrganizationId(organizationId);
        admission.setBranchId(branchId);
        admission.setStatus("DISCHARGED");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.changeStatus(id, "ADMITTED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));
    }

    @Test
    void listDelegatesToSearch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.hasPermission("RECEP_ADMISSION_VIEW")).thenReturn(true);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.searchForTenant(eq(organizationId), eq(branchId), eq(patientId), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(patientId, null, null, 0, 20);

        verify(repository).searchForTenant(eq(organizationId), eq(branchId), eq(patientId), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void transferPermissionCanListOnlyAdmittedAdmissionsWithinBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.hasPermission("RECEP_ADMISSION_VIEW")).thenReturn(false);
        when(authorizationService.hasPermission("IPD_ADMISSION_VIEW")).thenReturn(false);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.searchForTenant(eq(organizationId), eq(branchId), isNull(), isNull(),
                eq("ADMITTED"), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, "ADMITTED", 0, 20);

        verify(repository).searchForTenant(eq(organizationId), eq(branchId), isNull(), isNull(),
                eq("ADMITTED"), any(Pageable.class));
    }

    @Test
    void transferPermissionCannotListNonAdmittedOrUnfilteredAdmissions() {
        when(authorizationService.hasPermission("RECEP_ADMISSION_VIEW")).thenReturn(false);
        when(authorizationService.hasPermission("IPD_ADMISSION_VIEW")).thenReturn(false);

        assertThatThrownBy(() -> service.list(null, null, "DISCHARGED", 0, 20))
                .isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(() -> service.list(null, null, null, 0, 20))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void ownerAdmissionListIsOrganizationScopedAcrossBranches() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        when(repository.searchForTenant(eq(organizationId), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, null, 0, 20);

        verify(repository).searchForTenant(eq(organizationId), isNull(), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void createRejectsPatientFromAnotherOrganization() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId, UUID.randomUUID(), branchId)));

        assertThatThrownBy(() -> service.create(new AdmissionRequest(patientId, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode()).isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void receptionistCannotAdmitPatientFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient(patientId, organizationId, UUID.randomUUID())));

        assertThatThrownBy(() -> service.create(new AdmissionRequest(patientId, null, null, UUID.randomUUID(), null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode()).isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void getRejectsAdmissionFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        admission.setOrganizationId(organizationId);
        admission.setBranchId(UUID.randomUUID());
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode()).isEqualTo("ADMISSION_NOT_FOUND"));
    }

    private static Patient patient(UUID id, UUID organizationId, UUID branchId) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setOrganizationId(organizationId);
        patient.setBranchId(branchId);
        return patient;
    }
}
