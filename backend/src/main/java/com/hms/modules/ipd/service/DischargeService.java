package com.hms.modules.ipd.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.DischargeRequest;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Discharge;
import com.hms.modules.ipd.mapper.DischargeMapper;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.DischargeRepository;
import com.hms.modules.opd.service.NumberingService;
@Service
public class DischargeService {

    private static final String NOT_FOUND_CODE = "DISCHARGE_NOT_FOUND";
    private static final String ADMISSION_NOT_FOUND_CODE = "ADMISSION_NOT_FOUND";
    private static final String ALREADY_EXISTS_CODE = "DISCHARGE_ALREADY_EXISTS";
    private static final String INVALID_ADMISSION_STATE_CODE = "INVALID_ADMISSION_STATE";
    private static final String DRAFT_STATUS = "DRAFT";
    private static final String FINALIZED_STATUS = "FINALIZED";
    private static final String DISCHARGED_STATUS = "DISCHARGED";
    private static final Set<String> CLOSED_ADMISSION_STATUSES = Set.of("DISCHARGED", "CANCELLED");
    private static final String SEQUENCE_TYPE = "DISCHARGE";
    private static final String NUMBER_PREFIX = "DIS-";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Discharge";

    private final DischargeRepository repository;
    private final AdmissionRepository admissionRepository;
    private final BedAssignmentService bedAssignmentService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final NumberingService numberingService;
    private final IpdDischargeGate dischargeGate;

    public DischargeService(DischargeRepository repository,
                            AdmissionRepository admissionRepository,
                            BedAssignmentService bedAssignmentService,
                            AuthorizationService authorizationService,
                            AuditService auditService,
                            NumberingService numberingService, IpdDischargeGate dischargeGate) {
        this.repository = repository;
        this.admissionRepository = admissionRepository;
        this.bedAssignmentService = bedAssignmentService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.numberingService = numberingService;
        this.dischargeGate = dischargeGate;
    }

    @Transactional
    public DischargeResponse create(UUID admissionId, DischargeRequest request) {
        authorizationService.requirePermission("IPD_DISCHARGE");
        Admission admission = requireAdmission(admissionId);
        dischargeGate.medical(admissionId);
        if (admission.getStatus() == null || CLOSED_ADMISSION_STATUSES.contains(admission.getStatus())) {
            throw new ConflictException(INVALID_ADMISSION_STATE_CODE,
                    "A discharge can only be created for an open admission");
        }
        if (repository.existsByAdmissionId(admissionId)) {
            throw new ConflictException(ALREADY_EXISTS_CODE,
                    "A discharge already exists for this admission");
        }
        Instant now = Instant.now();
        Discharge entity = new Discharge();
        entity.setAdmissionId(admissionId);
        DischargeMapper.apply(entity, request);
        entity.setDischargeNumber(numberingService.next(
                SEQUENCE_TYPE, admission.getOrganizationId(), admission.getBranchId(), NUMBER_PREFIX));
        entity.setStatus(DRAFT_STATUS);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Discharge saved = repository.save(entity);
        closeAdmission(admission, now);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DISCHARGE_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(admission.getPatientId()));
        return DischargeMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public DischargeResponse get(UUID admissionId) {
        requireAdmission(admissionId);
        return DischargeMapper.toResponse(requireDischargeByAdmission(admissionId));
    }

    @Transactional
    public DischargeResponse finalize(UUID dischargeId) {
        authorizationService.requirePermission("IPD_DISCHARGE");
        Discharge entity = repository.findById(dischargeId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge not found"));
        dischargeGate.finalization(entity.getAdmissionId());
        if (FINALIZED_STATUS.equals(entity.getStatus())) {
            return DischargeMapper.toResponse(entity);
        }
        if (!DRAFT_STATUS.equals(entity.getStatus())) {
            throw new InvalidStateTransitionException("Discharge status transition is not allowed");
        }
        Instant now = Instant.now();
        entity.setStatus(FINALIZED_STATUS);
        entity.setFinalizedBy(currentUserId());
        entity.setFinalizedAt(now);
        entity.setUpdatedAt(now);
        Discharge saved = repository.save(entity);
        admissionRepository.findById(entity.getAdmissionId()).ifPresent(admission -> {
            closeAdmission(admission, now);
        });
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DISCHARGE_FINALIZE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DischargeMapper.toResponse(saved);
    }

    private void closeAdmission(Admission admission, Instant now) {
        if (!CLOSED_ADMISSION_STATUSES.contains(admission.getStatus())) {
            admission.setStatus(DISCHARGED_STATUS);
            if (admission.getDischargeAt() == null) {
                admission.setDischargeAt(now);
            }
            admission.setUpdatedAt(now);
            admissionRepository.save(admission);
        }
        bedAssignmentService.releaseActiveBedAt(admission.getId(), "DISCHARGE", admission.getDischargeAt());
    }

    private Admission requireAdmission(UUID admissionId) {
        return admissionRepository.findById(admissionId).orElseThrow(() ->
                new ResourceNotFoundException(ADMISSION_NOT_FOUND_CODE, "Admission not found"));
    }

    private Discharge requireDischargeByAdmission(UUID admissionId) {
        return repository.findFirstByAdmissionIdOrderByCreatedAtDesc(admissionId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Discharge not found"));
    }

    private UUID currentUserId() {
        return authorizationService.currentUserOptional().map(user -> user.userId()).orElse(null);
    }
}
