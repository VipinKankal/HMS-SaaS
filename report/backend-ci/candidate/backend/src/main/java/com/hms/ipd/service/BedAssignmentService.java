package com.hms.modules.ipd.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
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
import com.hms.modules.ipd.mapper.BedAssignmentMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedAssignmentRepository;
import com.hms.modules.ipd.repository.BedRepository;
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
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public BedAssignmentService(BedAssignmentRepository repository,
                                BedRepository bedRepository,
                                AdmissionRepository admissionRepository,
                                AuthorizationService authorizationService,
                                AuditService auditService) {
        this.repository = repository;
        this.bedRepository = bedRepository;
        this.admissionRepository = admissionRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public BedAssignmentResponse assignBed(UUID admissionId, BedAssignmentRequest request) {
        Admission admission = requireAdmission(admissionId);
        requireTenantScope(admission);
        requireAssignable(admission);
        authorizationService.requirePermission("IPD_BED_ASSIGN");
        if (repository.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, ACTIVE).isPresent()) {
            throw new ConflictException(BED_ALREADY_ASSIGNED_CODE,
                    "Admission already has an active bed assignment");
        }
        Bed bed = requireAvailableBed(request.bedId());
        BedAssignment saved = createAssignment(admissionId, bed);
        markOccupied(bed);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_ASSIGN", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId()));
        return BedAssignmentMapper.toResponse(saved);
    }

    @Transactional
    public BedAssignmentResponse transferBed(UUID admissionId, BedAssignmentRequest request) {
        Admission admission = requireAdmission(admissionId);
        requireTenantScope(admission);
        requireAssignable(admission);
        authorizationService.requirePermission("IPD_BED_TRANSFER");
        BedAssignment current = repository
                .findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, ACTIVE)
                .orElseThrow(() -> new ConflictException(NO_ACTIVE_ASSIGNMENT_CODE,
                        "Admission has no active bed assignment to transfer"));
        if (current.getBedId() != null && current.getBedId().equals(request.bedId())) {
            throw new BusinessValidationException("SAME_BED_TRANSFER",
                    "The transfer target bed must differ from the current bed");
        }
        Bed newBed = requireAvailableBed(request.bedId());
        String reason = (request.reason() == null || request.reason().isBlank())
                ? "BED_TRANSFER" : request.reason();
        release(current, reason);
        releaseBedResource(current.getBedId());
        BedAssignment saved = createAssignment(admissionId, newBed);
        markOccupied(newBed);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_TRANSFER", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId()));
        return BedAssignmentMapper.toResponse(saved);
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
        String reason = (request == null || request.reason() == null || request.reason().isBlank())
                ? "BED_RELEASE" : request.reason();
        release(current, reason);
        releaseBedResource(current.getBedId());
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_RELEASE", AUDIT_ENTITY_TYPE, current.getId())
                .withPatient(admission.getPatientId()));
        return BedAssignmentMapper.toResponse(current);
    }

    @Transactional
    public Optional<BedAssignmentResponse> releaseActiveBed(UUID admissionId, String reason) {
        Optional<BedAssignment> active = repository
                .findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId, ACTIVE);
        if (active.isEmpty()) {
            return Optional.empty();
        }
        BedAssignment assignment = active.get();
        release(assignment, reason == null || reason.isBlank() ? "ADMISSION_CLOSED" : reason);
        releaseBedResource(assignment.getBedId());
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "BED_RELEASE", AUDIT_ENTITY_TYPE, assignment.getId()));
        return Optional.of(BedAssignmentMapper.toResponse(assignment));
    }

    private BedAssignment createAssignment(UUID admissionId, Bed bed) {
        Instant now = Instant.now();
        BedAssignment entity = new BedAssignment();
        entity.setAdmissionId(admissionId);
        entity.setBedId(bed.getId());
        entity.setAssignedAt(now);
        entity.setStatus(ACTIVE);
        entity.setAssignedBy(currentUserId());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }

    private void release(BedAssignment assignment, String reason) {
        Instant now = Instant.now();
        assignment.setStatus(RELEASED);
        assignment.setReleasedAt(now);
        assignment.setReleaseReason(reason);
        assignment.setUpdatedAt(now);
        repository.save(assignment);
    }

    private void releaseBedResource(UUID bedId) {
        if (bedId == null) {
            return;
        }
        bedRepository.findById(bedId).ifPresent(bed -> {
            bed.setStatus(BED_AVAILABLE);
            bed.setUpdatedAt(Instant.now());
            bedRepository.save(bed);
        });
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
        Bed bed = bedRepository.findForUpdate(bedId).orElseThrow(() ->
                new ResourceNotFoundException(BED_NOT_FOUND_CODE, "Bed not found"));
        authorizationService.requireOrganizationMatch(bed.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bed.getBranchId())) {
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED",
                    "Bed belongs to a different branch");
        }
        if (!BED_AVAILABLE.equals(bed.getStatus())
                || repository.existsByBedIdAndStatus(bedId, ACTIVE)) {
            throw new ConflictException(BED_NOT_AVAILABLE_CODE, "Bed is not available for assignment");
        }
        return bed;
    }

    private void requireAssignable(Admission admission) {
        if (admission.getStatus() == null || !ASSIGNABLE_ADMISSION_STATUSES.contains(admission.getStatus())) {
            throw new ConflictException(INVALID_ADMISSION_STATE_CODE,
                    "Bed operations require an admitted admission");
        }
    }

    private Admission requireAdmission(UUID admissionId) {
        return admissionRepository.findById(admissionId).orElseThrow(() ->
                new ResourceNotFoundException(ADMISSION_NOT_FOUND_CODE, "Admission not found"));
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
