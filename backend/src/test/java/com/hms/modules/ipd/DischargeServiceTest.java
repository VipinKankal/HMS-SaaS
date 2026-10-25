package com.hms.modules.ipd;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Discharge;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.DischargeRepository;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.DischargeService;
import com.hms.modules.opd.service.NumberingService;
@ExtendWith(MockitoExtension.class)
class DischargeServiceTest {

    @Mock
    private DischargeRepository repository;

    @Mock
    private AdmissionRepository admissionRepository;

    @Mock
    private BedAssignmentService bedAssignmentService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private NumberingService numberingService;

    private DischargeService service;

    @BeforeEach
    void setUp() {
        service = new DischargeService(repository, admissionRepository, bedAssignmentService,
                authorizationService, auditService, numberingService,
                org.mockito.Mockito.mock(com.hms.modules.ipd.service.IpdDischargeGate.class));
    }

    @Test
    void createDraftsDischargeClosesAdmissionAndReleasesBed() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        UUID organizationId = admission.getOrganizationId();
        UUID branchId = admission.getBranchId();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(repository.existsByAdmissionId(admissionId)).thenReturn(false);
        when(numberingService.next("DISCHARGE", organizationId, branchId, "DIS-")).thenReturn("DIS-000001");
        when(repository.save(any(Discharge.class))).thenAnswer(invocation -> {
            Discharge entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        DischargeResponse response = service.create(admissionId,
                new DischargeRequest("NORMAL", "Recovered", null, "STABLE", null, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.dischargeNumber()).isEqualTo("DIS-000001");
        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(admission.getStatus()).isEqualTo("DISCHARGED");
        verify(bedAssignmentService).releaseActiveBedAt(org.mockito.ArgumentMatchers.eq(admissionId), org.mockito.ArgumentMatchers.eq("DISCHARGE"), any(java.time.Instant.class));
    }

    @Test
    void createRejectsClosedAdmission() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId))
                .thenReturn(Optional.of(admission(admissionId, "DISCHARGED")));

        assertThatThrownBy(() -> service.create(admissionId, new DischargeRequest(null, null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("INVALID_ADMISSION_STATE"));
    }

    @Test
    void createRejectsDuplicateDischarge() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        when(repository.existsByAdmissionId(admissionId)).thenReturn(true);

        assertThatThrownBy(() -> service.create(admissionId, new DischargeRequest(null, null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("DISCHARGE_ALREADY_EXISTS"));
    }

    @Test
    void getThrowsWhenAdmissionMissing() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(admissionId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));
    }

    @Test
    void finalizeMarksDischargeFinalized() {
        UUID dischargeId = UUID.randomUUID();
        Discharge discharge = new Discharge();
        discharge.setId(dischargeId);
        discharge.setAdmissionId(UUID.randomUUID());
        discharge.setStatus("DRAFT");
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));
        when(repository.save(any(Discharge.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DischargeResponse response = service.finalize(dischargeId);

        assertThat(response.status()).isEqualTo("FINALIZED");
        assertThat(response.finalizedAt()).isNotNull();
    }

    @Test
    void finalizeIsIdempotentForFinalizedDischarge() {
        UUID dischargeId = UUID.randomUUID();
        Discharge discharge = new Discharge();
        discharge.setId(dischargeId);
        discharge.setStatus("FINALIZED");
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));

        DischargeResponse response = service.finalize(dischargeId);

        assertThat(response.status()).isEqualTo("FINALIZED");
    }

    @Test
    void finalizeRejectsInvalidStatus() {
        UUID dischargeId = UUID.randomUUID();
        Discharge discharge = new Discharge();
        discharge.setId(dischargeId);
        discharge.setStatus("CANCELLED");
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));

        assertThatThrownBy(() -> service.finalize(dischargeId))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void finalizeThrowsWhenMissing() {
        UUID dischargeId = UUID.randomUUID();
        when(repository.findById(dischargeId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.finalize(dischargeId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("DISCHARGE_NOT_FOUND"));
    }

    private static Admission admission(UUID id, String status) {
        Admission admission = new Admission();
        admission.setId(id);
        admission.setPatientId(UUID.randomUUID());
        admission.setOrganizationId(UUID.randomUUID());
        admission.setBranchId(UUID.randomUUID());
        admission.setStatus(status);
        return admission;
    }
}
