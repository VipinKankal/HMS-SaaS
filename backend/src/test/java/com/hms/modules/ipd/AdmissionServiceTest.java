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
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
@ExtendWith(MockitoExtension.class)
class AdmissionServiceTest {

    @Mock
    private AdmissionRepository repository;

    @Mock
    private AdmissionTypeRepository admissionTypeRepository;

    @Mock
    private DoctorProfileRepository doctorProfileRepository;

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

    @Mock
    private UserRepository userRepository;

    private AdmissionService service;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient()
                .when(admissionTypeRepository.findByIdAndOrganizationId(
                        any(UUID.class), any(UUID.class)))
                .thenAnswer(invocation -> Optional.of(legacyType(
                        invocation.getArgument(0), invocation.getArgument(1),
                        "ELECTIVE", "Elective", "ACTIVE")));
        UUID actorId = UUID.randomUUID();
        User staff = new User();
        staff.setId(actorId);
        staff.setFirstName("Test");
        staff.setLastName("Receptionist");
        org.mockito.Mockito.lenient().when(authorizationService.currentUser())
                .thenReturn(new com.hms.security.AuthenticatedUser(
                        actorId, null, null, java.util.Set.of("RECEPTIONIST"), java.util.Set.of(), 0));
        org.mockito.Mockito.lenient().when(userRepository.findByIdAndOrganizationId(
                any(UUID.class), any(UUID.class))).thenReturn(Optional.of(staff));
        service = new AdmissionService(repository, admissionTypeRepository, patientRepository, doctorProfileRepository,
                bedAssignmentService,
                new AdmissionStateTransitionPolicy(), authorizationService, auditService, numberingService,
                org.mockito.Mockito.mock(com.hms.modules.ipd.service.IpdTariffSnapshots.class), userRepository);
    }

    @Test
    void createGeneratesNumberAndAdmitsPatient() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(numberingService.next("ADMISSION", organizationId, branchId, "ADM-")).thenReturn("ADM-000001");
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        AdmissionResponse response = service.create(new AdmissionRequest(
                patientId, null, "ELECTIVE", null, null, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.admissionTypeId()).isNull();
        assertThat(response.admissionTypeCode()).isEqualTo("ELECTIVE");
        assertThat(response.admissionNumber()).isEqualTo("ADM-000001");
        assertThat(response.status()).isEqualTo("ADMITTED");
        assertThat(response.patientId()).isEqualTo(patientId);
        assertThat(response.reason()).isNull();
        assertThat(response.admittedAt()).isNotNull();
        assertThat(response.createdBy()).isNotNull();
        assertThat(response.createdByName()).isEqualTo("Test Receptionist");
        assertThat(response.createdByRole()).isEqualTo("RECEPTIONIST");
        assertThat(response.createdAt()).isNotNull();
        verify(authorizationService).requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "RECEPTIONIST");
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
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(numberingService.next("ADMISSION", organizationId, branchId, "ADM-")).thenReturn("ADM-000002");
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        service.create(new AdmissionRequest(
                patientId, null, "EMERGENCY", null, bedId, "Observation"));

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
    void createRejectsLegacyUuidOnlyAdmissionType() {
        UUID admissionTypeId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), admissionTypeId, null, null, "Observation")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("LEGACY_ADMISSION_TYPE_NOT_ALLOWED"));
        verify(admissionTypeRepository, never()).findByIdAndOrganizationId(admissionTypeId, organizationId);
    }

    @Test
    void createRejectsMissingAdmissionType() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), null, null, null, "Observation")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_REQUIRED"));
    }

    @Test
    void createRejectsUnapprovedAdmissionTypeCode() {
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), null, "PLANNED", null, null, "Observation")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_INVALID"));
    }

    @Test
    void createAcceptsEveryApprovedEnumType() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        for (com.hms.modules.ipd.enums.AdmissionType type :
                com.hms.modules.ipd.enums.AdmissionType.values()) {
            AdmissionResponse response = service.create(new AdmissionRequest(
                    patientId, null, type.name(), null, null, "Clinical admission"));
            assertThat(response.admissionTypeCode()).isEqualTo(type.name());
        }

        verify(repository, org.mockito.Mockito.times(
                com.hms.modules.ipd.enums.AdmissionType.values().length)).save(any(Admission.class));
    }

    @Test
    void createRejectsAmbiguousLegacyUuidAndEnumInput() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID legacyTypeId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), legacyTypeId, "ELECTIVE", null, null, "Observation")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_AMBIGUOUS"));
        verify(admissionTypeRepository, never()).findByIdAndOrganizationId(legacyTypeId, organizationId);
    }

    @Test
    void createRejectsDuplicateActiveAdmissionBeforeSaving() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(repository.existsByOrganizationIdAndPatientIdAndStatusIn(
                organizationId, patientId, java.util.Set.of("ADMITTED", "ON_HOLD"))).thenReturn(true);

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                patientId, null, "ELECTIVE", null, null, "Observation")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("ACTIVE_ADMISSION_EXISTS"));

        verify(patientRepository).findForAdmissionByIdAndOrganizationId(patientId, organizationId);
        verify(repository, never()).save(any(Admission.class));
    }

    @Test
    void createRejectsDoctorWhoIsNotEligibleInTheActiveBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(doctorProfileRepository.existsEligibleForAdmission(doctorId, organizationId, branchId))
                .thenReturn(false);

        assertThatThrownBy(() -> service.create(
                new AdmissionRequest(patientId, null, "ELECTIVE", doctorId, null, "Observation")))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("DOCTOR_NOT_FOUND"));

        verify(repository, never()).save(any(Admission.class));
    }

    @Test
    void createValidatesAdmittingDoctorAgainstCurrentOrganizationAndBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, branchId)));
        when(doctorProfileRepository.existsEligibleForAdmission(doctorId, organizationId, branchId))
                .thenReturn(true);
        when(numberingService.next("ADMISSION", organizationId, branchId, "ADM-")).thenReturn("ADM-000003");
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        service.create(new AdmissionRequest(
                patientId, null, "ELECTIVE", doctorId, null, "Observation"));

        verify(doctorProfileRepository).existsEligibleForAdmission(doctorId, organizationId, branchId);
    }

    @Test
    void updateCannotMoveAnActiveAdmissionToAPatientWhoAlreadyHasOne() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        UUID existingPatientId = UUID.randomUUID();
        UUID targetPatientId = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(admissionId);
        admission.setOrganizationId(organizationId);
        admission.setBranchId(branchId);
        admission.setPatientId(existingPatientId);
        admission.setStatus("ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.findByIdAndOrganizationId(admissionId, organizationId)).thenReturn(Optional.of(admission));
        when(patientRepository.findForAdmissionByIdAndOrganizationId(targetPatientId, organizationId))
                .thenReturn(Optional.of(patient(targetPatientId, organizationId, branchId)));
        when(repository.existsByOrganizationIdAndPatientIdAndStatusInAndIdNot(
                organizationId, targetPatientId, java.util.Set.of("ADMITTED", "ON_HOLD"), admissionId))
                .thenReturn(true);

        assertThatThrownBy(() -> service.update(admissionId,
                new AdmissionRequest(targetPatientId, null, null, null, "Observation")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("ACTIVE_ADMISSION_EXISTS"));

        verify(patientRepository).findForAdmissionByIdAndOrganizationId(targetPatientId, organizationId);
        verify(repository, never()).save(any(Admission.class));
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
    void listPreservesLegacyMasterDetailsAndUnresolvedAdmissionTypes() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID legacyTypeId = UUID.randomUUID();
        UUID unresolvedTypeId = UUID.randomUUID();
        Admission customAdmission = new Admission();
        customAdmission.setId(UUID.randomUUID());
        customAdmission.setOrganizationId(organizationId);
        customAdmission.setBranchId(branchId);
        customAdmission.setAdmissionTypeId(legacyTypeId);
        Admission unresolvedAdmission = new Admission();
        unresolvedAdmission.setId(UUID.randomUUID());
        unresolvedAdmission.setOrganizationId(organizationId);
        unresolvedAdmission.setBranchId(branchId);
        unresolvedAdmission.setAdmissionTypeId(unresolvedTypeId);
        Admission plannedAdmission = new Admission();
        plannedAdmission.setId(UUID.randomUUID());
        plannedAdmission.setOrganizationId(organizationId);
        plannedAdmission.setBranchId(branchId);
        plannedAdmission.setAdmissionTypeCode("PLANNED");
        Admission directAdmission = new Admission();
        directAdmission.setId(UUID.randomUUID());
        directAdmission.setOrganizationId(organizationId);
        directAdmission.setBranchId(branchId);
        directAdmission.setAdmissionTypeCode("DIRECT");
        Admission unknownCodeAdmission = new Admission();
        unknownCodeAdmission.setId(UUID.randomUUID());
        unknownCodeAdmission.setOrganizationId(organizationId);
        unknownCodeAdmission.setBranchId(branchId);
        unknownCodeAdmission.setAdmissionTypeCode("CUSTOM_OLD");

        when(authorizationService.hasPermission("RECEP_ADMISSION_VIEW")).thenReturn(true);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.searchForTenant(eq(organizationId), eq(branchId), isNull(), isNull(), isNull(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        customAdmission, unresolvedAdmission, plannedAdmission, directAdmission,
                        unknownCodeAdmission)));
        when(admissionTypeRepository.findByIdInAndOrganizationId(
                List.of(legacyTypeId, unresolvedTypeId), organizationId))
                .thenReturn(List.of(legacyType(
                        legacyTypeId, organizationId, "CUSTOM_OBS", "Legacy Observation", "INACTIVE")));

        var response = service.list(null, null, null, 0, 20);

        assertThat(response.content().get(0).admissionTypeId()).isEqualTo(legacyTypeId);
        assertThat(response.content().get(0).admissionTypeCode()).isNull();
        assertThat(response.content().get(0).admissionTypeLabel()).isEqualTo("Legacy Observation");
        assertThat(response.content().get(0).admissionTypeLegacyCode()).isEqualTo("CUSTOM_OBS");
        assertThat(response.content().get(1).admissionTypeId()).isEqualTo(unresolvedTypeId);
        assertThat(response.content().get(1).admissionTypeCode()).isNull();
        assertThat(response.content().get(1).admissionTypeLabel()).isEqualTo("Legacy Admission Type");
        assertThat(response.content().get(1).admissionTypeLegacyCode()).isNull();
        assertThat(response.content().get(2).admissionTypeCode()).isEqualTo("PLANNED");
        assertThat(response.content().get(2).admissionTypeLabel()).isEqualTo("Planned");
        assertThat(response.content().get(3).admissionTypeCode()).isEqualTo("DIRECT");
        assertThat(response.content().get(3).admissionTypeLabel()).isEqualTo("Direct");
        assertThat(response.content().get(4).admissionTypeCode()).isNull();
        assertThat(response.content().get(4).admissionTypeLabel()).isEqualTo("Legacy Admission Type");
        assertThat(response.content().get(4).admissionTypeLegacyCode()).isEqualTo("CUSTOM_OLD");
        verify(admissionTypeRepository).findByIdInAndOrganizationId(
                List.of(legacyTypeId, unresolvedTypeId), organizationId);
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
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, UUID.randomUUID(), branchId)));

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                patientId, null, "ELECTIVE", null, null, "Observation")))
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
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, UUID.randomUUID())));

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                patientId, null, "ELECTIVE", null, UUID.randomUUID(), "Observation")))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode()).isEqualTo("PATIENT_NOT_FOUND"));
    }

    @Test
    void hospitalAdminCannotAdmitPatientFromAnotherBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(patientRepository.findForAdmissionByIdAndOrganizationId(patientId, organizationId))
                .thenReturn(Optional.of(patient(patientId, organizationId, UUID.randomUUID())));

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                patientId, null, "ELECTIVE", null, UUID.randomUUID(), "Observation")))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                .isEqualTo("PATIENT_NOT_FOUND"));
        verify(repository, never()).save(any(Admission.class));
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

    private static com.hms.modules.ipd.entity.AdmissionType legacyType(
            UUID id, UUID organizationId, String code, String name, String status) {
        com.hms.modules.ipd.entity.AdmissionType type = new com.hms.modules.ipd.entity.AdmissionType();
        type.setId(id);
        type.setOrganizationId(organizationId);
        type.setCode(code);
        type.setName(name);
        type.setStatus(status);
        return type;
    }
}
