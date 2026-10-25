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
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.AdmissionTypeRepository;
import com.hms.modules.ipd.service.AdmissionService;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.opd.service.NumberingService;
@ExtendWith(MockitoExtension.class)
class AdmissionServiceTest {

    @Mock
    private AdmissionRepository repository;

    @Mock
    private AdmissionTypeRepository admissionTypeRepository;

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
        service = new AdmissionService(repository, admissionTypeRepository, bedAssignmentService,
                new AdmissionStateTransitionPolicy(), authorizationService, auditService, numberingService,
                org.mockito.Mockito.mock(com.hms.modules.ipd.service.IpdTariffSnapshots.class),
                org.mockito.Mockito.mock(com.hms.modules.ipd.service.IpdDischargeGate.class));
    }

    @Test
    void createGeneratesNumberAndAdmitsPatient() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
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
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(numberingService.next("ADMISSION", organizationId, branchId, "ADM-")).thenReturn("ADM-000002");
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> {
            Admission entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        service.create(new AdmissionRequest(UUID.randomUUID(), null, null, bedId, null));

        verify(bedAssignmentService).assignBedAt(any(UUID.class), any(BedAssignmentRequest.class), any(java.time.Instant.class));
    }

    @Test
    void createThrowsWhenAdmissionTypeMissing() {
        UUID admissionTypeId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(admissionTypeRepository.existsById(admissionTypeId)).thenReturn(false);

        assertThatThrownBy(() -> service.create(new AdmissionRequest(
                UUID.randomUUID(), admissionTypeId, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_TYPE_NOT_FOUND"));
    }

    @Test
    void changeStatusClosesAdmissionAndReleasesBed() {
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        admission.setOrganizationId(UUID.randomUUID());
        admission.setStatus("ADMITTED");
        when(repository.findById(id)).thenReturn(Optional.of(admission));
        when(repository.save(any(Admission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AdmissionResponse response = service.changeStatus(id, "DISCHARGED");

        assertThat(response.status()).isEqualTo("DISCHARGED");
        assertThat(response.dischargeAt()).isNotNull();
        verify(bedAssignmentService).releaseActiveBedAt(eq(id), any(String.class), any(java.time.Instant.class));
    }

    @Test
    void changeStatusRejectsInvalidTransition() {
        UUID id = UUID.randomUUID();
        Admission admission = new Admission();
        admission.setId(id);
        admission.setOrganizationId(UUID.randomUUID());
        admission.setStatus("DISCHARGED");
        when(repository.findById(id)).thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.changeStatus(id, "ADMITTED"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void getThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));
    }

    @Test
    void listDelegatesToSearch() {
        UUID patientId = UUID.randomUUID();
        when(repository.search(eq(patientId), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(patientId, null, null, 0, 20);

        verify(repository).search(eq(patientId), isNull(), isNull(), any(Pageable.class));
    }
}
