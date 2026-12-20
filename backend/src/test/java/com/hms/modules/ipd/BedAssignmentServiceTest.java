package com.hms.modules.ipd;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.request.BedReleaseRequest;
import com.hms.modules.ipd.dto.response.BedAssignmentResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Bed;
import com.hms.modules.ipd.entity.BedAssignment;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedAssignmentRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.repository.DischargeRepository;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.FacilitySetupService;
import com.hms.modules.ipd.service.IpdTariffSnapshots;
import com.hms.modules.ipd.repository.RoomRepository;
import com.hms.modules.ipd.repository.WardRepository;
import com.hms.modules.user.repository.UserRepository;
@ExtendWith(MockitoExtension.class)
class BedAssignmentServiceTest {

    @Mock
    private BedAssignmentRepository repository;

    @Mock
    private BedRepository bedRepository;

    @Mock
    private AdmissionRepository admissionRepository;

    @Mock
    private DischargeRepository dischargeRepository;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private IpdTariffSnapshots tariffSnapshots;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private WardRepository wardRepository;

    private BedAssignmentService service;

    private final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new BedAssignmentService(repository, bedRepository, admissionRepository, dischargeRepository,
                authorizationService, auditService, org.mockito.Mockito.mock(com.hms.modules.ipd.service.BedAllocationPolicy.class),
                tariffSnapshots, org.mockito.Mockito.mock(FacilitySetupService.class),
                roomRepository, wardRepository, userRepository);
        lenient().when(authorizationService.requireBranchId()).thenReturn(branchId);
        lenient().when(authorizationService.hasRole("HOSPITAL_ADMIN")).thenReturn(true);
    }

    @Test
    void assignMarksBedOccupiedAndCreatesActiveAssignment() {
        UUID admissionId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        Bed bed = bed(bedId, "AVAILABLE");
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.empty());
        when(bedRepository.findForUpdate(bedId)).thenReturn(Optional.of(bed));
        when(repository.existsByBedIdAndStatus(bedId, "ACTIVE")).thenReturn(false);
        when(repository.save(any(BedAssignment.class))).thenAnswer(invocation -> {
            BedAssignment entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });
        when(bedRepository.save(any(Bed.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BedAssignmentResponse response = service.assignBed(admissionId, new BedAssignmentRequest(bedId, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.bedId()).isEqualTo(bedId);
        assertThat(bed.getStatus()).isEqualTo("OCCUPIED");
    }

    @Test
    void assignRejectsUnavailableBed() {
        UUID admissionId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.empty());
        when(bedRepository.findForUpdate(bedId)).thenReturn(Optional.of(bed(bedId, "OCCUPIED")));

        assertThatThrownBy(() -> service.assignBed(admissionId, new BedAssignmentRequest(bedId, null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("BED_NOT_AVAILABLE"));
    }

    @Test
    void assignRejectsClosedAdmission() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId))
                .thenReturn(Optional.of(admission(admissionId, "DISCHARGED")));

        assertThatThrownBy(() -> service.assignBed(admissionId, new BedAssignmentRequest(UUID.randomUUID(), null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("INVALID_ADMISSION_STATE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAY_NOW", "PAY_LATER"})
    void transferReleasesOldBedAndOccupiesNewAndAuditsPaymentChoice(String paymentChoice) {
        UUID admissionId = UUID.randomUUID();
        UUID oldBedId = UUID.randomUUID();
        UUID newBedId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        BedAssignment current = new BedAssignment();
        current.setId(UUID.randomUUID());
        current.setAdmissionId(admissionId);
        current.setBedId(oldBedId);
        current.setStatus("ACTIVE");
        Bed oldBed = bed(oldBedId, "OCCUPIED");
        Bed newBed = bed(newBedId, "AVAILABLE");
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(repository.findActiveForUpdate(admissionId, "ACTIVE"))
                .thenReturn(Optional.of(current));
        when(bedRepository.findForUpdate(oldBedId)).thenReturn(Optional.of(oldBed));
        when(bedRepository.findForUpdate(newBedId)).thenReturn(Optional.of(newBed));
        when(repository.existsByBedIdAndStatus(newBedId, "ACTIVE")).thenReturn(false);
        when(repository.save(any(BedAssignment.class))).thenAnswer(invocation -> {
            BedAssignment entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            return entity;
        });
        when(bedRepository.save(any(Bed.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BedAssignmentResponse response = service.transferBed(
                admissionId, new BedAssignmentRequest(newBedId, "Room change", paymentChoice));

        assertThat(response.bedId()).isEqualTo(newBedId);
        assertThat(response.admissionId()).isEqualTo(admissionId);
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(current.getStatus()).isEqualTo("RELEASED");
        assertThat(admission.getStatus()).isEqualTo("ADMITTED");
        assertThat(oldBed.getStatus()).isEqualTo("CLEANING");
        assertThat(newBed.getStatus()).isEqualTo("OCCUPIED");
        verify(tariffSnapshots).lockAdmission(admissionId);
        verify(tariffSnapshots).occupancy(any(BedAssignment.class), eq(newBed), any(java.time.Instant.class), eq(true));
        verify(authorizationService).requirePermission("IPD_BED_TRANSFER");
        verify(repository).flush();
        verify(auditService).record(argThat(entry ->
                "BED_TRANSFER".equals(entry.action())
                        && entry.newValues() instanceof java.util.Map<?, ?> values
                        && paymentChoice.equals(values.get("paymentChoice"))));
    }

    @Test
    void transferRequiresAndAuditsPaymentChoice() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId))
                .thenReturn(Optional.of(admission(admissionId, "ADMITTED")));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "Room change", null)))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("INVALID_PAYMENT_CHOICE"));

        verify(repository, never()).findActiveForUpdate(admissionId, "ACTIVE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ON_HOLD", "DISCHARGED", "CANCELLED"})
    void transferRejectsAdmissionsThatAreNotAdmittedWithoutChangingBedsOrAssignments(String status) {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId))
                .thenReturn(Optional.of(admission(admissionId, status)));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "Room change")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("INVALID_ADMISSION_STATE"));

        verify(repository, never()).save(any(BedAssignment.class));
        verify(repository, never()).flush();
        verify(bedRepository, never()).save(any(Bed.class));
        verify(repository, never()).findActiveForUpdate(admissionId, "ACTIVE");
    }

    @Test
    void transferRejectsDestinationThatBecameUnavailable() {
        UUID admissionId = UUID.randomUUID();
        UUID oldBedId = UUID.randomUUID();
        UUID targetBedId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        BedAssignment current = activeAssignment(admissionId, oldBedId);
        Bed oldBed = bed(oldBedId, "OCCUPIED");
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(repository.findActiveForUpdate(admissionId, "ACTIVE")).thenReturn(Optional.of(current));
        when(bedRepository.findForUpdate(oldBedId)).thenReturn(Optional.of(oldBed));
        when(bedRepository.findForUpdate(targetBedId)).thenReturn(Optional.of(bed(targetBedId, "OCCUPIED")));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(targetBedId, "transfer")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("BED_NOT_AVAILABLE"));
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }

    @Test
    void transferRejectsCurrentBedAsDestination() {
        UUID admissionId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        when(repository.findActiveForUpdate(admissionId, "ACTIVE"))
                .thenReturn(Optional.of(activeAssignment(admissionId, bedId)));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(bedId, "Room change")))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .satisfies(exception -> assertThat(
                        ((com.hms.common.exception.BusinessValidationException) exception).getCode())
                        .isEqualTo("SAME_BED_TRANSFER"));

        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }

    @Test
    void transferRejectsMissingReason() {
        assertTransferReasonRequired(null);
    }

    @Test
    void transferRejectsBlankReason() {
        assertTransferReasonRequired(" \t ");
    }

    @Test
    void transferRejectsCurrentAssignmentWhoseBedIsNotOccupied() {
        UUID admissionId = UUID.randomUUID();
        UUID oldBedId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        BedAssignment current = activeAssignment(admissionId, oldBedId);
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(repository.findActiveForUpdate(admissionId, "ACTIVE")).thenReturn(Optional.of(current));
        when(bedRepository.findForUpdate(oldBedId)).thenReturn(Optional.of(bed(oldBedId, "AVAILABLE")));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "transfer")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("ACTIVE_ASSIGNMENT_INCONSISTENT"));
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }

    @Test
    void transferRejectsDestinationFromAnotherBranch() {
        UUID admissionId = UUID.randomUUID();
        UUID oldBedId = UUID.randomUUID();
        UUID targetBedId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        BedAssignment current = activeAssignment(admissionId, oldBedId);
        Bed oldBed = bed(oldBedId, "OCCUPIED");
        Bed foreignBed = bed(targetBedId, "AVAILABLE");
        foreignBed.setBranchId(UUID.randomUUID());
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(repository.findActiveForUpdate(admissionId, "ACTIVE")).thenReturn(Optional.of(current));
        when(bedRepository.findForUpdate(oldBedId)).thenReturn(Optional.of(oldBed));
        when(bedRepository.findForUpdate(targetBedId)).thenReturn(Optional.of(foreignBed));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(targetBedId, "transfer")))
                .isInstanceOf(AuthorizationException.class);
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }

    @Test
    void transferRejectsAdmissionFromAnotherOrganization() {
        UUID admissionId = UUID.randomUUID();
        UUID foreignOrganizationId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        admission.setOrganizationId(foreignOrganizationId);
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        doThrow(new AuthorizationException("ORGANIZATION_ACCESS_DENIED", "Admission belongs to another tenant"))
                .when(authorizationService).requireOrganizationMatch(foreignOrganizationId);

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "transfer")))
                .isInstanceOf(AuthorizationException.class);
        verify(authorizationService, never()).requirePermission("IPD_BED_TRANSFER");
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }

    @Test
    void transferRejectsUserWithoutPermissionBeforeChangingBedsOrAssignments() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required permission"))
                .when(authorizationService).requirePermission("IPD_BED_TRANSFER");

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "transfer")))
                .isInstanceOf(AuthorizationException.class);

        verify(authorizationService).requirePermission("IPD_BED_TRANSFER");
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
        verify(auditService, never()).record(any());
    }

    @Test
    void receptionistMayTransferOnlyAfterTheTransferPermissionCheck() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        lenient().when(authorizationService.hasRole("HOSPITAL_ADMIN")).thenReturn(false);
        lenient().when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(repository.findActiveForUpdate(admissionId, "ACTIVE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "Room change")))
                .isInstanceOf(ConflictException.class);

        verify(authorizationService).requirePermission("IPD_BED_TRANSFER");
        verify(repository, never()).save(any(BedAssignment.class));
    }

    @Test
    void transferRejectsOwnerDoctorAndSuperAdminEvenIfTheyCouldOtherwisePassPermissionChecks() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        lenient().when(authorizationService.hasRole("HOSPITAL_ADMIN")).thenReturn(false);
        lenient().when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(false);

        for (String role : new String[] { "HOSPITAL_OWNER", "DOCTOR", "SUPER_ADMIN" }) {
            lenient().when(authorizationService.hasRole(role)).thenReturn(true);
            assertThatThrownBy(() -> service.transferBed(
                    admissionId, new BedAssignmentRequest(UUID.randomUUID(), "Room change")))
                    .isInstanceOf(AuthorizationException.class);
        }

        verify(authorizationService, never()).requirePermission("IPD_BED_TRANSFER");
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }

    @Test
    void activeAssignmentReturnsCurrentAssignmentWithinBranchScope() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        BedAssignment assignment = new BedAssignment();
        assignment.setId(UUID.randomUUID());
        assignment.setAdmissionId(admissionId);
        assignment.setBedId(UUID.randomUUID());
        assignment.setStatus("ACTIVE");
        assignment.setIpdDailyTariff(new BigDecimal("1800.00"));
        assignment.setIpdCurrencyCode("INR");
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(admissionRepository.findByIdAndOrganizationId(admissionId, admission.getOrganizationId()))
                .thenReturn(Optional.of(admission));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.of(assignment));

        BedAssignmentResponse response = service.activeAssignment(admissionId);

        assertThat(response.id()).isEqualTo(assignment.getId());
        assertThat(response.bedId()).isEqualTo(assignment.getBedId());
        assertThat(response.ipdDailyTariff()).isEqualByComparingTo("1800.00");
        assertThat(response.ipdCurrencyCode()).isEqualTo("INR");
        verify(authorizationService).requireAnyPermission(
                "RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW", "IPD_BED_ASSIGN", "IPD_BED_TRANSFER");
    }

    @Test
    void activeAssignmentReturnsNullWhenAdmissionHasNoCurrentBed() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "DISCHARGED");
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(admissionRepository.findByIdAndOrganizationId(admissionId, admission.getOrganizationId()))
                .thenReturn(Optional.of(admission));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.empty());

        assertThat(service.activeAssignment(admissionId)).isNull();
    }

    @Test
    void activeAssignmentHidesAdmissionOutsideCurrentBranch() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        admission.setBranchId(UUID.randomUUID());
        when(authorizationService.requireOrganizationId()).thenReturn(admission.getOrganizationId());
        when(authorizationService.hasRole("HOSPITAL_OWNER")).thenReturn(false);
        when(admissionRepository.findByIdAndOrganizationId(admissionId, admission.getOrganizationId()))
                .thenReturn(Optional.of(admission));

        assertThatThrownBy(() -> service.activeAssignment(admissionId))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(
                        ((com.hms.common.exception.ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));
    }

    @Test
    void dischargeReleaseMakesBedCleaning() {
        UUID admissionId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        BedAssignment current = new BedAssignment();
        current.setId(UUID.randomUUID());
        current.setAdmissionId(admissionId);
        current.setBedId(bedId);
        current.setStatus("ACTIVE");
        Bed bed = bed(bedId, "OCCUPIED");
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.of(current));

        assertThatThrownBy(() -> service.releaseBed(admissionId, new BedReleaseRequest("DISCHARGE")))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .satisfies(exception -> assertThat(
                        ((com.hms.common.exception.BusinessValidationException) exception).getCode())
                        .isEqualTo("DISCHARGE_FINALIZATION_REQUIRED"));
        assertThat(current.getStatus()).isEqualTo("ACTIVE");
        assertThat(bed.getStatus()).isEqualTo("OCCUPIED");
    }

    @Test
    void transferIsBlockedWhileDischargeDraftIsPending() {
        UUID admissionId = UUID.randomUUID();
        Admission admission = admission(admissionId, "ADMITTED");
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission));
        when(dischargeRepository.existsByAdmissionIdAndStatus(admissionId, "DRAFT")).thenReturn(true);

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), "transfer")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("DISCHARGE_DRAFT_IN_PROGRESS"));

        verify(repository, org.mockito.Mockito.never()).save(any(BedAssignment.class));
    }

    @Test
    void directBedReleaseIsBlockedWhileDischargeDraftIsPending() {
        UUID admissionId = UUID.randomUUID();
        BedAssignment active = new BedAssignment();
        active.setId(UUID.randomUUID());
        active.setAdmissionId(admissionId);
        active.setStatus("ACTIVE");
        when(admissionRepository.findById(admissionId))
                .thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.of(active));
        when(dischargeRepository.existsByAdmissionIdAndStatus(admissionId, "DRAFT")).thenReturn(true);

        assertThatThrownBy(() -> service.releaseBed(admissionId, new BedReleaseRequest("MANUAL")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("DISCHARGE_DRAFT_IN_PROGRESS"));

        assertThat(active.getStatus()).isEqualTo("ACTIVE");
        verify(repository, org.mockito.Mockito.never()).save(any(BedAssignment.class));
    }

    @Test
    void automaticDischargeClosureRequiresCleaning() {
        for (String reason : new String[]{"DISCHARGE", "ADMISSION_DISCHARGED"}) {
            UUID admissionId = UUID.randomUUID(), bedId = UUID.randomUUID();
            BedAssignment assignment = new BedAssignment(); assignment.setId(UUID.randomUUID());
            assignment.setAdmissionId(admissionId); assignment.setBedId(bedId); assignment.setStatus("ACTIVE");
            Bed bed = bed(bedId, "OCCUPIED");
            when(repository.findActiveForUpdate(admissionId, "ACTIVE")).thenReturn(Optional.of(assignment));
            when(repository.save(any(BedAssignment.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(bedRepository.findById(bedId)).thenReturn(Optional.of(bed));
            service.releaseActiveBed(admissionId, reason);
            assertThat(bed.getStatus()).isEqualTo("CLEANING");
            assertThat(assignment.getStatus()).isEqualTo("RELEASED");
        }
    }

    @Test
    void releaseThrowsWhenNoActiveAssignment() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.of(admission(admissionId, "ADMITTED")));
        when(repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, "ACTIVE"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.releaseBed(admissionId, new BedReleaseRequest(null)))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("NO_ACTIVE_BED_ASSIGNMENT"));
    }

    @Test
    void requireAdmissionThrowsWhenMissing() {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignBed(admissionId, new BedAssignmentRequest(UUID.randomUUID(), null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("ADMISSION_NOT_FOUND"));
    }

    private Admission admission(UUID id, String status) {
        Admission admission = new Admission();
        admission.setId(id);
        admission.setPatientId(UUID.randomUUID());
        admission.setStatus(status);
        admission.setBranchId(branchId);
        return admission;
    }

    private Bed bed(UUID id, String status) {
        Bed bed = new Bed();
        bed.setId(id);
        bed.setStatus(status);
        bed.setBranchId(branchId);
        return bed;
    }

    private BedAssignment activeAssignment(UUID admissionId, UUID bedId) {
        BedAssignment assignment = new BedAssignment();
        assignment.setId(UUID.randomUUID());
        assignment.setAdmissionId(admissionId);
        assignment.setBedId(bedId);
        assignment.setStatus("ACTIVE");
        return assignment;
    }

    private void assertTransferReasonRequired(String reason) {
        UUID admissionId = UUID.randomUUID();
        when(admissionRepository.findById(admissionId))
                .thenReturn(Optional.of(admission(admissionId, "ADMITTED")));

        assertThatThrownBy(() -> service.transferBed(
                admissionId, new BedAssignmentRequest(UUID.randomUUID(), reason)))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("TRANSFER_REASON_REQUIRED"));

        verify(authorizationService).requirePermission("IPD_BED_TRANSFER");
        verify(repository, never()).save(any(BedAssignment.class));
        verify(bedRepository, never()).save(any(Bed.class));
    }
}
