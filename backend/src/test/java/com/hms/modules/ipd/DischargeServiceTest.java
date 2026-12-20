package com.hms.modules.ipd;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.dto.request.DischargeClearanceDecisionRequest;
import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.response.BedAssignmentResponse;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Discharge;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.DischargeRepository;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.DischargeService;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.ipd.service.IpdDischargeGate;
import com.hms.modules.ipd.service.IpdMedicalClearanceAuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DischargeServiceTest {

    @Mock private DischargeRepository repository;
    @Mock private AdmissionRepository admissionRepository;
    @Mock private BedAssignmentService bedAssignmentService;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;
    @Mock private NumberingService numberingService;
    @Mock private IpdDischargeGate dischargeGate;
    @Mock private IpdBillingService billingService;
    @Mock private IpdMedicalClearanceAuthorizationService medicalClearanceAuthorization;
    @Mock private JdbcTemplate jdbc;

    private DischargeService service;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(authorizationService.currentUser())
                .thenReturn(new com.hms.security.AuthenticatedUser(
                        UUID.randomUUID(), null, null, java.util.Set.of("RECEPTIONIST"), java.util.Set.of(), 0));
        service = new DischargeService(repository, admissionRepository, bedAssignmentService,
                authorizationService, auditService, numberingService, dischargeGate, billingService,
                medicalClearanceAuthorization, jdbc);
    }

    @Test
    void draftCreationKeepsAdmissionAndBedAssignmentActive() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        Instant cutoff = Instant.now().minusSeconds(60);
        stubAdmissionAccess(admission);
        when(repository.findActiveWorkflowForUpdate(admissionId)).thenReturn(Optional.empty());
        when(bedAssignmentService.requireActiveAssignmentForDischarge(admission))
                .thenReturn(assignment(admissionId, cutoff.minusSeconds(60)));
        when(numberingService.next("DISCHARGE", admission.getOrganizationId(),
                admission.getBranchId(), "DIS-")).thenReturn("DIS-000001");
        when(repository.save(any(Discharge.class))).thenAnswer(invocation -> {
            Discharge entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        DischargeResponse response = service.create(admissionId, request(cutoff));

        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(response.dischargeReason()).isEqualTo("Routine discharge");
        assertThat(response.handoverReceivedBy()).isEqualTo("Asha Verma");
        assertThat(response.handoverRelationship()).isEqualTo("SELF");
        assertThat(response.handoverContactNumber()).isEqualTo("+919876543210");
        assertThat(response.effectiveDischargeAt()).isEqualTo(cutoff);
        assertThat(admission.getStatus()).isEqualTo("ADMITTED");
        assertThat(admission.getDischargeAt()).isNull();
        verify(bedAssignmentService).requireActiveAssignmentForDischarge(admission);
        verify(billingService).postFinalChargesForDischarge(admissionId);
        verify(bedAssignmentService, never()).releaseActiveBedAt(
                eq(admissionId), eq("DISCHARGE"), any(Instant.class));
        verify(dischargeGate, never()).finalization(admissionId);
        ArgumentCaptor<Object[]> clearanceArguments = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("insert into discharge_clearances"), clearanceArguments.capture());
        assertThat(clearanceArguments.getValue()).contains("MEDICAL").doesNotContain("BILLING");
    }

    @Test
    void retryWithSameCutoffReturnsExistingDraftWithoutCreatingAnother() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        Instant cutoff = Instant.now().minusSeconds(60);
        Discharge existing = discharge(admissionId, "DRAFT", cutoff);
        stubAdmissionAccess(admission);
        when(repository.findActiveWorkflowForUpdate(admissionId)).thenReturn(Optional.of(existing));

        DischargeResponse response = service.create(admissionId, request(cutoff));

        assertThat(response.id()).isEqualTo(existing.getId());
        verify(billingService).postFinalChargesForDischarge(admissionId);
        verify(repository, never()).save(any(Discharge.class));
        verify(bedAssignmentService, never()).releaseActiveBedAt(
                eq(admissionId), eq("DISCHARGE"), any(Instant.class));
    }

    @Test
    void createRejectsClosedAdmission() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "DISCHARGED");
        stubAdmissionAccess(admission);

        assertThatThrownBy(() -> service.create(admissionId, request(Instant.now().minusSeconds(30))))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("INVALID_ADMISSION_STATE"));
    }

    @Test
    void createRejectsExistingDischargeWorkflow() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        stubAdmissionAccess(admission);
        when(repository.findActiveWorkflowForUpdate(admissionId))
                .thenReturn(Optional.of(discharge(admissionId, "DRAFT", Instant.now().minusSeconds(60))));

        assertThatThrownBy(() -> service.create(admissionId, request(Instant.now().minusSeconds(30))))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("DISCHARGE_ALREADY_EXISTS"));
    }

    @Test
    void createRejectsAdmissionFromAnotherBranch() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(admissionRepository.findForUpdateByIdAndOrganizationId(admissionId, admission.getOrganizationId()))
                .thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.create(admissionId, request(Instant.now().minusSeconds(30))))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));

        verify(repository, never()).save(any(Discharge.class));
        verifyNoInteractions(jdbc);
    }

    @Test
    void unauthorizedMedicalClearanceApprovalIsRejected() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        stubAdmissionAccess(admission);
        doThrow(new AuthorizationException("IPD_MEDICAL_CLEARANCE_ACCESS_DENIED", "Not assigned"))
                .when(medicalClearanceAuthorization).requireAuthorizedDoctor(admission);

        assertThatThrownBy(() -> service.decideClearance(admissionId, "MEDICAL",
                new DischargeClearanceDecisionRequest("APPROVED", "Reviewed")))
                .isInstanceOf(AuthorizationException.class);

        verify(repository, never()).findActiveWorkflowForUpdate(admissionId);
        verifyNoInteractions(jdbc);
    }

    @Test
    void manualBillingClearanceApprovalIsRejectedBecauseItIsAutomatic() {
        UUID admissionId = UUID.randomUUID();
        assertThatThrownBy(() -> service.decideClearance(admissionId, "BILLING",
                new DischargeClearanceDecisionRequest("APPROVED", "Reviewed")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("IPD_BILLING_CLEARANCE_AUTOMATIC"));

        verifyNoInteractions(admissionRepository, repository, jdbc, billingService);
    }

    @Test
    void medicalClearanceDecisionRequiresRemarks() {
        assertThatThrownBy(() -> service.decideClearance(UUID.randomUUID(), "MEDICAL",
                new DischargeClearanceDecisionRequest("APPROVED", "  ")))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("MEDICAL_CLEARANCE_REMARKS_REQUIRED"));

        verifyNoInteractions(admissionRepository, repository, jdbc, billingService,
                medicalClearanceAuthorization);
    }

    @Test
    void clearanceDecisionRejectsCrossTenantAdmission() {
        UUID admissionId = UUID.randomUUID();
        UUID currentOrganization = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(currentOrganization);
        when(admissionRepository.findForUpdateByIdAndOrganizationId(admissionId, currentOrganization))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.decideClearance(admissionId, "MEDICAL",
                new DischargeClearanceDecisionRequest("APPROVED", "Reviewed")))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));

        verifyNoInteractions(repository, jdbc);
    }

    @Test
    void clearanceDecisionRejectsCrossBranchAdmission() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(admissionRepository.findForUpdateByIdAndOrganizationId(admissionId, admission.getOrganizationId()))
                .thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.decideClearance(admissionId, "MEDICAL",
                new DischargeClearanceDecisionRequest("APPROVED", "Reviewed")))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));

        verifyNoInteractions(repository, jdbc, billingService);
    }

    @Test
    void platformAdministratorCannotApproveClearance() {
        doThrow(new AuthorizationException("IPD_MEDICAL_CLEARANCE_ACCESS_DENIED", "Platform administrators denied"))
                .when(medicalClearanceAuthorization).requireActiveDoctor();

        assertThatThrownBy(() -> service.pendingClearances("MEDICAL"))
                .isInstanceOf(AuthorizationException.class);

        verify(medicalClearanceAuthorization).requireActiveDoctor();
    }

    @Test
    void finalizeRequiresValidClearanceAndSettlementGateBeforeStateChanges() {
        UUID dischargeId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        Discharge discharge = discharge(admissionId, "DRAFT", Instant.now().minusSeconds(60));
        discharge.setId(dischargeId);
        stubAdmissionAccess(admission);
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));
        when(repository.findActiveWorkflowForUpdate(admissionId)).thenReturn(Optional.of(discharge));
        when(bedAssignmentService.requireActiveAssignmentForDischarge(admission))
                .thenReturn(assignment(admissionId, discharge.getEffectiveDischargeAt().minusSeconds(30)));
        org.mockito.Mockito.doThrow(new com.hms.common.exception.BusinessValidationException(
                "IPD_BILLING_REVIEW_REQUIRED", "Billing settlement is required"))
                .when(dischargeGate).finalization(admissionId);

        assertThatThrownBy(() -> service.finalize(dischargeId))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class);

        assertThat(admission.getStatus()).isEqualTo("ADMITTED");
        assertThat(admission.getDischargeAt()).isNull();
        assertThat(discharge.getStatus()).isEqualTo("DRAFT");
        verify(bedAssignmentService, never()).releaseActiveBedAt(
                eq(admissionId), eq("DISCHARGE"), any(Instant.class));
    }

    @Test
    void finalizeClosesAdmissionAndReleasesBedAtEffectiveTimestamp() {
        UUID dischargeId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        Instant cutoff = Instant.now().minusSeconds(60);
        Admission admission = admission(admissionId, "ADMITTED");
        Discharge discharge = discharge(admissionId, "DRAFT", cutoff);
        discharge.setId(dischargeId);
        stubAdmissionAccess(admission);
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));
        when(repository.findActiveWorkflowForUpdate(admissionId)).thenReturn(Optional.of(discharge));
        when(bedAssignmentService.requireActiveAssignmentForDischarge(admission))
                .thenReturn(assignment(admissionId, cutoff.minusSeconds(30)));
        when(repository.save(any(Discharge.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(bedAssignmentService.releaseActiveBedAt(
                eq(admissionId), eq("DISCHARGE"), any(Instant.class)))
                .thenReturn(Optional.of(assignment(admissionId, cutoff)));
        when(jdbc.queryForObject(anyString(), eq(String.class), any(UUID.class), any(UUID.class)))
                .thenReturn("Reception Staff");

        DischargeResponse response = service.finalize(dischargeId);

        assertThat(response.status()).isEqualTo("FINALIZED");
        assertThat(response.finalizedAt()).isNotNull();
        assertThat(response.finalizedBy()).isNotNull();
        assertThat(response.finalizedByName()).isEqualTo("Reception Staff");
        assertThat(response.finalizedByRole()).isEqualTo("RECEPTIONIST");
        assertThat(admission.getStatus()).isEqualTo("DISCHARGED");
        assertThat(response.effectiveDischargeAt()).isEqualTo(cutoff);
        assertThat(admission.getDischargeAt()).isEqualTo(cutoff);
        verify(admissionRepository).save(admission);
        verify(bedAssignmentService).releaseActiveBedAt(
                admissionId, "DISCHARGE", cutoff);
        verify(dischargeGate).finalization(admissionId);
        verify(authorizationService).requireAnyRole("HOSPITAL_ADMIN", "RECEPTIONIST");
    }

    @Test
    void finalizeRejectsWhenTheActiveBedAssignmentWasClosed() {
        UUID dischargeId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        Discharge discharge = discharge(admissionId, "DRAFT", Instant.now().minusSeconds(60));
        discharge.setId(dischargeId);
        stubAdmissionAccess(admission);
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));
        when(repository.findActiveWorkflowForUpdate(admissionId)).thenReturn(Optional.of(discharge));
        when(bedAssignmentService.requireActiveAssignmentForDischarge(admission))
                .thenThrow(new ConflictException(
                        "NO_ACTIVE_BED_ASSIGNMENT", "Discharge requires an active bed assignment"));

        assertThatThrownBy(() -> service.finalize(dischargeId))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("NO_ACTIVE_BED_ASSIGNMENT"));

        assertThat(admission.getStatus()).isEqualTo("ADMITTED");
        assertThat(admission.getDischargeAt()).isNull();
        assertThat(discharge.getStatus()).isEqualTo("DRAFT");
        verify(dischargeGate, never()).finalization(admissionId);
        verify(bedAssignmentService, never()).releaseActiveBedAt(
                eq(admissionId), eq("DISCHARGE"), any(Instant.class));
    }

    @Test
    void finalizeIsIdempotentForAlreadyFinalizedDischarge() {
        UUID dischargeId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        Discharge discharge = discharge(admissionId, "FINALIZED", Instant.now().minusSeconds(60));
        discharge.setId(dischargeId);
        stubAdmissionAccess(admission(admissionId, "DISCHARGED"));
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));
        when(repository.findActiveWorkflowForUpdate(admissionId)).thenReturn(Optional.of(discharge));

        DischargeResponse response = service.finalize(dischargeId);

        assertThat(response.status()).isEqualTo("FINALIZED");
        verify(dischargeGate, never()).finalization(admissionId);
        verify(bedAssignmentService, never()).releaseActiveBedAt(
                eq(admissionId), eq("DISCHARGE"), any(Instant.class));
    }

    @Test
    void finalizeRejectsDischargeFromAnotherBranch() {
        UUID dischargeId = UUID.randomUUID();
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        when(admissionRepository.findForUpdateByIdAndOrganizationId(admissionId, admission.getOrganizationId()))
                .thenReturn(Optional.of(admission));
        Discharge discharge = discharge(admissionId, "DRAFT", Instant.now().minusSeconds(60));
        discharge.setId(dischargeId);
        when(repository.findById(dischargeId)).thenReturn(Optional.of(discharge));

        assertThatThrownBy(() -> service.finalize(dischargeId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));

        verify(dischargeGate, never()).finalization(admissionId);
        verify(repository, never()).save(any(Discharge.class));
    }

    @Test
    void finalizeThrowsWhenDischargeMissing() {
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
        admission.setAdmittedAt(Instant.now().minusSeconds(3600));
        admission.setStatus(status);
        return admission;
    }

    private static DischargeRequest request(Instant cutoff) {
        return new DischargeRequest("NORMAL", "Routine discharge", "Asha Verma", "SELF",
                "+919876543210", "Recovered", null, "STABLE", null, null, cutoff);
    }

    private static Discharge discharge(UUID admissionId, String status, Instant cutoff) {
        Discharge discharge = new Discharge();
        discharge.setId(UUID.randomUUID());
        discharge.setAdmissionId(admissionId);
        discharge.setStatus(status);
        discharge.setEffectiveDischargeAt(cutoff);
        return discharge;
    }

    private static BedAssignmentResponse assignment(UUID admissionId, Instant assignedAt) {
        return new BedAssignmentResponse(UUID.randomUUID(), admissionId, UUID.randomUUID(),
                assignedAt, null, "ACTIVE", null, null, assignedAt, assignedAt, null, null);
    }

    private void stubAdmissionAccess(Admission admission) {
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.requireBranchId()).thenReturn(admission.getBranchId());
        when(admissionRepository.findForUpdateByIdAndOrganizationId(
                admission.getId(), admission.getOrganizationId())).thenReturn(Optional.of(admission));
    }
}
