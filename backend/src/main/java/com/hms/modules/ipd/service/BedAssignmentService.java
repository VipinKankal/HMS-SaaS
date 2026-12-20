package com.hms.modules.ipd.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Objects;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.request.BedReleaseRequest;
import com.hms.modules.ipd.dto.response.BedAssignmentResponse;
import com.hms.modules.ipd.dto.response.BedTransferHistoryResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Bed;
import com.hms.modules.ipd.entity.BedAssignment;
import com.hms.modules.ipd.mapper.BedAssignmentMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedAssignmentRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.ipd.repository.DischargeRepository;
import com.hms.modules.ipd.repository.RoomRepository;
import com.hms.modules.ipd.repository.WardRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;

@Service
public class BedAssignmentService {

    private static final String ACTIVE = "ACTIVE";
    private static final String RELEASED = "RELEASED";
    private static final String BED_AVAILABLE = "AVAILABLE";
    private static final String BED_OCCUPIED = "OCCUPIED";
    private static final String ADMISSION_NOT_FOUND_CODE = "ADMISSION_NOT_FOUND";
    private static final String BED_NOT_FOUND_CODE = "BED_NOT_FOUND";
    private static final String INVALID_ADMISSION_STATE_CODE = "INVALID_ADMISSION_STATE";
    private static final String BED_NOT_AVAILABLE_CODE = "BED_NOT_AVAILABLE";
    private static final String BED_ALREADY_ASSIGNED_CODE = "BED_ALREADY_ASSIGNED";
    private static final String NO_ACTIVE_ASSIGNMENT_CODE = "NO_ACTIVE_BED_ASSIGNMENT";
    private static final Set<String> ASSIGNABLE_ADMISSION_STATUSES = Set.of("ADMITTED", "ON_HOLD");
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "BedAssignment";

    private final BedAssignmentRepository repository;
    private final BedRepository bedRepository;
    private final AdmissionRepository admissionRepository;
    private final DischargeRepository dischargeRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final BedAllocationPolicy allocationPolicy;
    private final IpdTariffSnapshots tariffSnapshots;
    private final FacilitySetupService facilitySetup;
    private final RoomRepository roomRepository;
    private final WardRepository wardRepository;
    private final UserRepository userRepository;

    public BedAssignmentService(BedAssignmentRepository repository,
            BedRepository bedRepository,
            AdmissionRepository admissionRepository,
            DischargeRepository dischargeRepository,
            AuthorizationService authorizationService,
            AuditService auditService, BedAllocationPolicy allocationPolicy,
            IpdTariffSnapshots tariffSnapshots, FacilitySetupService facilitySetup,
            RoomRepository roomRepository, WardRepository wardRepository,
            UserRepository userRepository) {
        this.repository = repository;
        this.bedRepository = bedRepository;
        this.admissionRepository = admissionRepository;
        this.dischargeRepository = dischargeRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.allocationPolicy = allocationPolicy;
        this.tariffSnapshots = tariffSnapshots;
        this.facilitySetup = facilitySetup;
        this.roomRepository = roomRepository;
        this.wardRepository = wardRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public BedAssignmentResponse assignBed(UUID admissionId, BedAssignmentRequest request) {
        return assignBedAt(admissionId, request, Instant.now());
    }

    @Transactional
    public BedAssignmentResponse assignBedAt(UUID admissionId, BedAssignmentRequest request, Instant assignedAt) {
        Admission admission = requireAdmission(admissionId);
        requireTenantScope(admission);
        requireAssignable(admission);
        authorizationService.requirePermission("IPD_BED_ASSIGN");
        if (repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, ACTIVE).isPresent()) {
            throw new ConflictException(BED_ALREADY_ASSIGNED_CODE,
                    "Admission already has an active bed assignment");
        }
        Bed bed = requireAvailableBed(request.bedId());
        allocationPolicy.requireEligible(admission, bed);
        BedAssignment saved = createAssignment(admissionId, bed, assignedAt,
                authorizationService.hasRole("RECEPTIONIST"));
        markOccupied(bed);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_ASSIGN", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId()));
        auditTariffMatch(saved, admission);
        return BedAssignmentMapper.toResponse(saved);
    }

    @Transactional
    public BedAssignmentResponse transferBed(UUID admissionId, BedAssignmentRequest request) {
        Admission admission = requireAdmission(admissionId);
        requireTenantScope(admission);
        requireAdmittedForTransfer(admission);
        boolean excludedRole = authorizationService.hasRole("HOSPITAL_OWNER")
                || authorizationService.hasRole("DOCTOR")
                || authorizationService.hasRole("SUPER_ADMIN");
        if (excludedRole || (!authorizationService.hasRole("HOSPITAL_ADMIN")
                && !authorizationService.hasRole("RECEPTIONIST"))) {
            throw new AuthorizationException("ACCESS_DENIED",
                    "Only Hospital Admin and Receptionist may transfer beds");
        }
        authorizationService.requirePermission("IPD_BED_TRANSFER");
        if (request.reason() == null || request.reason().isBlank()) {
            throw new BusinessValidationException("TRANSFER_REASON_REQUIRED",
                    "A transfer reason is required.");
        }
        String paymentChoice = request.paymentChoice() == null
                ? ""
                : request.paymentChoice().trim().toUpperCase(java.util.Locale.ROOT);
        if (!Set.of("PAY_NOW", "PAY_LATER").contains(paymentChoice)) {
            throw new BusinessValidationException("INVALID_PAYMENT_CHOICE",
                    "Choose Pay Now or Pay Later for the bed transfer.");
        }
        requireNoDischargeDraft(admissionId);
        BedAssignment current = repository
                .findActiveForUpdate(admissionId, ACTIVE)
                .orElseThrow(() -> new ConflictException(NO_ACTIVE_ASSIGNMENT_CODE,
                        "Admission has no active bed assignment to transfer"));
        if (current.getBedId() != null && current.getBedId().equals(request.bedId())) {
            throw new BusinessValidationException("SAME_BED_TRANSFER",
                    "The transfer target bed must differ from the current bed");
        }
        Bed currentBed = requireOccupiedBed(admission, current);
        Bed newBed = requireAvailableBed(request.bedId());
        allocationPolicy.requireEligible(admission, newBed);
        String reason = request.reason().trim();
        Instant transferredAt = Instant.now();
        release(current, reason, transferredAt);
        // Free the unique active-admission slot before inserting its replacement.
        repository.flush();
        releaseBedResource(currentBed, true);
        BedAssignment saved = createAssignment(admissionId, newBed, transferredAt, true);
        markOccupied(newBed);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_TRANSFER", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId())
                .withSnapshot(null, Map.of("paymentChoice", paymentChoice)));
        auditTariffMatch(saved, admission);
        return BedAssignmentMapper.toResponse(saved);
    }

    private void auditTariffMatch(BedAssignment assignment, Admission admission) {
        if (assignment.getIpdTariffVersionId() == null) {
            return;
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "IPD_TARIFF_MATCHED", AUDIT_ENTITY_TYPE, assignment.getId())
                .withPatient(admission.getPatientId())
                .withSnapshot(null, Map.of(
                        "bedId", assignment.getBedId(),
                        "priceVersionId", assignment.getIpdTariffVersionId(),
                        "dailyPrice", assignment.getIpdDailyTariff(),
                        "currencyCode", assignment.getIpdCurrencyCode())));
    }

    @Transactional
    public BedAssignmentResponse releaseBed(UUID admissionId, BedReleaseRequest request) {
        Admission admission = requireAdmission(admissionId);
        requireTenantScope(admission);
        BedAssignment current = repository
                .findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, ACTIVE)
                .orElseThrow(() -> new ConflictException(NO_ACTIVE_ASSIGNMENT_CODE,
                        "Admission has no active bed assignment to release"));
        authorizationService.requirePermission("IPD_BED_RELEASE");
        requireNoDischargeDraft(admissionId);
        String reason = (request == null || request.reason() == null || request.reason().isBlank())
                ? "BED_RELEASE"
                : request.reason();
        if (isDischargeReason(reason)) {
            throw new BusinessValidationException("DISCHARGE_FINALIZATION_REQUIRED",
                    "Discharge bed release is permitted only during finalized discharge");
        }
        release(current, reason);
        releaseBedResource(current.getBedId());
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_RELEASE", AUDIT_ENTITY_TYPE, current.getId())
                .withPatient(admission.getPatientId()));
        return BedAssignmentMapper.toResponse(current);
    }

    @Transactional(readOnly = true)
    public BedAssignmentResponse activeAssignment(UUID admissionId) {
        requireAdmissionViewAccess(admissionId);
        return repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, ACTIVE)
                .map(BedAssignmentMapper::toResponse)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public java.util.List<BedTransferHistoryResponse> transferHistory(UUID admissionId) {
        Admission admission = requireAdmissionViewAccess(admissionId);
        List<BedAssignment> assignments = repository.findByAdmissionIdOrderByAssignedAtAscIdAsc(admissionId);
        List<BedTransferHistoryResponse> history = new ArrayList<>();
        for (int i = 0; i + 1 < assignments.size(); i++) {
            BedAssignment oldAssignment = assignments.get(i);
            BedAssignment newAssignment = assignments.get(i + 1);
            if (!RELEASED.equals(oldAssignment.getStatus())
                    || oldAssignment.getReleasedAt() == null
                    || !oldAssignment.getReleasedAt().equals(newAssignment.getAssignedAt())
                    || oldAssignment.getBedId() == null
                    || newAssignment.getBedId() == null
                    || oldAssignment.getBedId().equals(newAssignment.getBedId())) {
                continue;
            }
            BedTransferHistoryResponse.BedPlacement oldBed = placement(oldAssignment, admission);
            BedTransferHistoryResponse.BedPlacement newBed = placement(newAssignment, admission);
            UUID performedByUserId = newAssignment.getAssignedBy();
            String performedByName = performedByUserId == null ? null
                    : userRepository.findByIdAndOrganizationId(performedByUserId, admission.getOrganizationId())
                            .map(BedAssignmentService::displayName)
                            .orElse(null);
            history.add(new BedTransferHistoryResponse(
                    oldBed,
                    newBed,
                    oldAssignment.getReleasedAt(),
                    oldAssignment.getReleaseReason(),
                    performedByUserId,
                    performedByName));
        }
        return history;
    }

    @Transactional
    public BedAssignmentResponse requireActiveAssignmentForDischarge(Admission admission) {
        requireTenantScope(admission);
        BedAssignment assignment = repository.findActiveForUpdate(admission.getId(), ACTIVE)
                .orElseThrow(() -> new ConflictException(
                        NO_ACTIVE_ASSIGNMENT_CODE, "Discharge requires an active bed assignment"));
        if (assignment.getBedId() == null) {
            throw new ConflictException(NO_ACTIVE_ASSIGNMENT_CODE,
                    "Discharge requires an active bed assignment");
        }
        Bed bed = bedRepository.findForUpdate(assignment.getBedId())
                .orElseThrow(() -> new ResourceNotFoundException(BED_NOT_FOUND_CODE, "Bed not found"));
        authorizationService.requireOrganizationMatch(bed.getOrganizationId());
        if (!admission.getBranchId().equals(bed.getBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "BRANCH_ACCESS_DENIED", "Assigned bed belongs to a different branch");
        }
        if (!bed.getActive() || !BED_OCCUPIED.equals(bed.getStatus())) {
            throw new ConflictException(BED_NOT_AVAILABLE_CODE,
                    "Discharge requires the assigned bed to remain occupied");
        }
        return BedAssignmentMapper.toResponse(assignment);
    }

    public void lockAdmissionForLifecycle(UUID admissionId) {
        tariffSnapshots.lockAdmission(admissionId);
    }

    @Transactional
    public Optional<BedAssignmentResponse> releaseActiveBed(UUID admissionId, String reason) {
        return releaseActiveBedAt(admissionId, reason, Instant.now());
    }

    @Transactional
    public Optional<BedAssignmentResponse> releaseActiveBedAt(UUID admissionId, String reason, Instant releasedAt) {
        Optional<BedAssignment> active = repository.findActiveForUpdate(admissionId, ACTIVE);
        if (active.isEmpty()) {
            return Optional.empty();
        }
        BedAssignment assignment = active.get();
        release(assignment, reason == null || reason.isBlank() ? "ADMISSION_CLOSED" : reason, releasedAt);
        releaseBedResource(assignment.getBedId(), isDischargeReason(reason));
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_RELEASE", AUDIT_ENTITY_TYPE, assignment.getId()));
        return Optional.of(BedAssignmentMapper.toResponse(assignment));
    }

    private BedAssignment createAssignment(UUID admissionId, Bed bed, Instant now, boolean requirePrice) {
        BedAssignment entity = new BedAssignment();
        entity.setId(UUID.randomUUID());
        entity.setAdmissionId(admissionId);
        entity.setBedId(bed.getId());
        entity.setAssignedAt(now);
        entity.setStatus(ACTIVE);
        entity.setAssignedBy(currentUserId());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        tariffSnapshots.occupancy(entity, bed, now, requirePrice);
        return repository.save(entity);
    }

    private void release(BedAssignment assignment, String reason) {
        release(assignment, reason, Instant.now());
    }

    private void release(BedAssignment assignment, String reason, Instant now) {
        assignment.setStatus(RELEASED);
        assignment.setReleasedAt(now);
        assignment.setReleaseReason(reason);
        assignment.setUpdatedAt(now);
        repository.save(assignment);
    }

    private static boolean isDischargeReason(String reason) {
        return reason != null && Set.of("DISCHARGE", "ADMISSION_DISCHARGED")
                .contains(reason.trim().toUpperCase());
    }

    private void requireNoDischargeDraft(UUID admissionId) {
        if (dischargeRepository.existsByAdmissionIdAndStatus(admissionId, "DRAFT")) {
            throw new ConflictException("DISCHARGE_DRAFT_IN_PROGRESS",
                    "Bed release and transfer are blocked while a discharge draft is pending");
        }
    }

    private void releaseBedResource(UUID bedId) {
        releaseBedResource(bedId, false);
    }

    private void releaseBedResource(UUID bedId, boolean discharged) {
        if (bedId == null) {
            return;
        }
        bedRepository.findById(bedId).ifPresent(bed -> releaseBedResource(bed, discharged));
    }

    private void releaseBedResource(Bed bed, boolean discharged) {
        bed.setStatus(discharged ? "CLEANING" : BED_AVAILABLE);
        bed.setUpdatedAt(Instant.now());
        bedRepository.save(bed);
    }

    private void markOccupied(Bed bed) {
        bed.setStatus(BED_OCCUPIED);
        bed.setUpdatedAt(Instant.now());
        bedRepository.save(bed);
    }

    private Bed requireAvailableBed(UUID bedId) {
        if (bedId == null) {
            throw new BusinessValidationException("BED_ID_REQUIRED", "A bedId is required");
        }
        Bed bed = bedRepository.findForUpdate(bedId)
                .orElseThrow(() -> new ResourceNotFoundException(BED_NOT_FOUND_CODE, "Bed not found"));
        authorizationService.requireOrganizationMatch(bed.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bed.getBranchId())) {
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED",
                    "Bed belongs to a different branch");
        }
        facilitySetup.requireRecordVisible(bed.getFacilitySetupId(), bed.getCreatedBy());
        if (!bed.getActive() || !BED_AVAILABLE.equals(bed.getStatus())
                || repository.existsByBedIdAndStatus(bedId, ACTIVE)) {
            throw new ConflictException(BED_NOT_AVAILABLE_CODE, "Bed is not available for assignment");
        }
        return bed;
    }

    private Bed requireOccupiedBed(Admission admission, BedAssignment assignment) {
        if (assignment.getBedId() == null) {
            throw new ConflictException(NO_ACTIVE_ASSIGNMENT_CODE,
                    "Admission has no active bed assignment to transfer");
        }
        Bed bed = bedRepository.findForUpdate(assignment.getBedId())
                .orElseThrow(() -> new ResourceNotFoundException(BED_NOT_FOUND_CODE, "Assigned bed not found"));
        authorizationService.requireOrganizationMatch(bed.getOrganizationId());
        if (!Objects.equals(admission.getOrganizationId(), bed.getOrganizationId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "ORGANIZATION_ACCESS_DENIED", "Assigned bed belongs to a different organization");
        }
        if (!Objects.equals(admission.getBranchId(), bed.getBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "BRANCH_ACCESS_DENIED", "Assigned bed belongs to a different branch");
        }
        if (!bed.getActive() || bed.getDeletedAt() != null || !BED_OCCUPIED.equals(bed.getStatus())) {
            throw new ConflictException("ACTIVE_ASSIGNMENT_INCONSISTENT",
                    "The active bed assignment is inconsistent with the current bed status");
        }
        return bed;
    }

    private void requireAssignable(Admission admission) {
        if (admission.getStatus() == null || !ASSIGNABLE_ADMISSION_STATUSES.contains(admission.getStatus())) {
            throw new ConflictException(INVALID_ADMISSION_STATE_CODE,
                    "Bed operations require an admitted admission");
        }
    }

    private void requireAdmittedForTransfer(Admission admission) {
        if (!"ADMITTED".equals(admission.getStatus())) {
            throw new ConflictException(INVALID_ADMISSION_STATE_CODE,
                    "Only admitted admissions may transfer beds");
        }
    }

    private Admission requireAdmissionViewAccess(UUID admissionId) {
        Admission admission = admissionRepository.findByIdAndOrganizationId(
                admissionId, authorizationService.requireOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        ADMISSION_NOT_FOUND_CODE, "Admission not found"));
        if (!authorizationService.hasRole("HOSPITAL_OWNER")
                && !authorizationService.requireBranchId().equals(admission.getBranchId())) {
            throw new ResourceNotFoundException(ADMISSION_NOT_FOUND_CODE, "Admission not found");
        }
        if (!authorizationService.hasRole("HOSPITAL_OWNER")) {
            authorizationService.requireAnyPermission(
                    "RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW", "IPD_BED_ASSIGN", "IPD_BED_TRANSFER");
        }
        return admission;
    }

    private BedTransferHistoryResponse.BedPlacement placement(BedAssignment assignment, Admission admission) {
        UUID bedId = assignment.getBedId();
        Bed bed = bedRepository.findById(bedId)
                .orElseThrow(() -> new ResourceNotFoundException(BED_NOT_FOUND_CODE, "Bed not found"));
        if (!Objects.equals(bed.getOrganizationId(), admission.getOrganizationId())
                || !Objects.equals(bed.getBranchId(), admission.getBranchId())) {
            throw new ResourceNotFoundException(BED_NOT_FOUND_CODE, "Bed not found");
        }
        String wardName = bed.getWardId() == null ? null
                : wardRepository.findById(bed.getWardId())
                        .filter(ward -> Objects.equals(ward.getOrganizationId(), admission.getOrganizationId())
                                && Objects.equals(ward.getBranchId(), admission.getBranchId()))
                        .map(ward -> ward == null ? null : ward.getName())
                        .orElse(null);
        String roomNumber = bed.getRoomId() == null ? null
                : roomRepository.findById(bed.getRoomId())
                        .filter(room -> Objects.equals(room.getOrganizationId(), admission.getOrganizationId())
                                && Objects.equals(room.getBranchId(), admission.getBranchId()))
                        .map(room -> room.getRoomNumber())
                        .orElse(null);
        return new BedTransferHistoryResponse.BedPlacement(
                bed.getId(), assignment.getId(), wardName, roomNumber, bed.getBedNumber());
    }

    private static String displayName(User user) {
        return java.util.stream.Stream.of(user.getFirstName(), user.getMiddleName(), user.getLastName())
                .filter(name -> name != null && !name.isBlank())
                .map(name -> name.trim())
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private Admission requireAdmission(UUID admissionId) {
        tariffSnapshots.lockAdmission(admissionId);
        return admissionRepository.findById(admissionId)
                .orElseThrow(() -> new ResourceNotFoundException(ADMISSION_NOT_FOUND_CODE, "Admission not found"));
    }

    private void requireTenantScope(Admission admission) {
        authorizationService.requireOrganizationMatch(admission.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(admission.getBranchId())) {
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED",
                    "Admission belongs to a different branch");
        }
    }

    private UUID currentUserId() {
        return authorizationService.currentUserOptional().map(user -> user.userId()).orElse(null);
    }
}
