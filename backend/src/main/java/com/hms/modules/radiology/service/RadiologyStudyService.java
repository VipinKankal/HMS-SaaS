package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.mapper.RadiologyStudyMapper;
import com.hms.modules.radiology.dto.request.RadiologyScheduleRequest;
import com.hms.modules.radiology.policy.RadiologyStudyStatusTransitionPolicy;
import com.hms.modules.radiology.repository.RadiologyModalityRepository;
import com.hms.modules.radiology.repository.RadiologyStudyRepository;

@Service
public class RadiologyStudyService {

    private static final String STUDY_NOT_FOUND_CODE = "RADIOLOGY_STUDY_NOT_FOUND";
    private static final String ORDER_NOT_ORDERED_CODE = "RADIOLOGY_ORDER_NOT_SCHEDULABLE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyStudy";
    private static final String STATUS_SCHEDULED = "SCHEDULED";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String ORDER_STATUS_ORDERED = "ORDERED";
    private static final String ORDER_STATUS_SCHEDULED = "SCHEDULED";
    private static final String ORDER_STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String ORDER_STATUS_COMPLETED = "COMPLETED";

    private final RadiologyStudyRepository repository;
    private final RadiologyModalityRepository modalityRepository;
    private final RadiologyStudyStatusTransitionPolicy transitionPolicy;
    private final RadiologyOrderService orderService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RadiologyStudyService(RadiologyStudyRepository repository,
            RadiologyModalityRepository modalityRepository,
            RadiologyStudyStatusTransitionPolicy transitionPolicy,
            RadiologyOrderService orderService,
            AuthorizationService authorizationService,
            AuditService auditService) {
        this.repository = repository;
        this.modalityRepository = modalityRepository;
        this.transitionPolicy = transitionPolicy;
        this.orderService = orderService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public RadiologyStudyResponse schedule(UUID orderId, RadiologyScheduleRequest request) {
        authorizationService.requirePermission("PACS_STUDY_CREATE");
        RadiologyOrder order = orderService.requireOrder(orderId);
        if (!ORDER_STATUS_ORDERED.equals(order.getStatus())) {
            throw new ConflictException(ORDER_NOT_ORDERED_CODE,
                    "Only radiology orders in ORDERED status can be scheduled");
        }
        RadiologyModality modality = requireModality(request.modalityId());
        authorizationService.requireOrganizationMatch(modality.getOrganizationId());

        RadiologyStudy study = new RadiologyStudy();
        study.setRadiologyOrderId(orderId);
        study.setModalityId(request.modalityId());
        study.setProcedureId(order.getProcedureId());
        study.setAccessionNumber(order.getAccessionNumber());
        study.setStatus(STATUS_SCHEDULED);
        study.setTechnicianUserId(request.technicianUserId());
        Instant now = Instant.now();
        study.setCreatedAt(now);
        study.setUpdatedAt(now);
        RadiologyStudy saved = repository.save(study);
        orderService.advanceStatus(orderId, ORDER_STATUS_SCHEDULED);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_STUDY_SCHEDULED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return RadiologyStudyMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyStudyResponse> list(UUID orderId, String status, int page, int size) {
        authorizationService.requirePermission("PACS_VIEW");
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RadiologyStudy> results = repository.search(orderId, status, branchId, pageRequest);
        return PageResponse.from(results, RadiologyStudyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RadiologyStudyResponse get(UUID studyId) {
        authorizationService.requirePermission("PACS_VIEW");
        RadiologyStudy study = requireStudy(studyId);
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        RadiologyOrder order = orderService.requireOrder(study.getRadiologyOrderId());
        if (branchId != null && !branchId.equals(order.getBranchId())) {
            throw new ResourceNotFoundException(STUDY_NOT_FOUND_CODE, "Radiology study not found");
        }
        return RadiologyStudyMapper.toResponse(study);
    }

    @Transactional
    public RadiologyStudyResponse start(UUID studyId) {
        authorizationService.requirePermission("PACS_STUDY_CREATE");
        RadiologyStudy study = requireStudy(studyId);
        transitionPolicy.validate(study.getStatus(), STATUS_IN_PROGRESS);
        study.setStatus(STATUS_IN_PROGRESS);
        study.setPerformedAt(Instant.now());
        if (study.getTechnicianUserId() == null) {
            study.setTechnicianUserId(authorizationService.currentUserId());
        }
        study.setUpdatedAt(Instant.now());
        RadiologyStudy saved = repository.save(study);
        RadiologyOrder order = orderService.requireOrder(saved.getRadiologyOrderId());
        orderService.advanceStatus(order.getId(), ORDER_STATUS_IN_PROGRESS);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_STUDY_STARTED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return RadiologyStudyMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyStudyResponse complete(UUID studyId) {
        authorizationService.requirePermission("PACS_STUDY_CREATE");
        RadiologyStudy study = requireStudy(studyId);
        transitionPolicy.validate(study.getStatus(), STATUS_COMPLETED);
        study.setStatus(STATUS_COMPLETED);
        study.setCompletedAt(Instant.now());
        study.setUpdatedAt(Instant.now());
        RadiologyStudy saved = repository.save(study);
        RadiologyOrder order = orderService.requireOrder(saved.getRadiologyOrderId());
        orderService.advanceStatus(order.getId(), ORDER_STATUS_COMPLETED);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_STUDY_COMPLETED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return RadiologyStudyMapper.toResponse(saved);
    }

    public RadiologyStudy requireStudy(UUID studyId) {
        RadiologyStudy study = repository.findById(studyId)
                .orElseThrow(() -> new ResourceNotFoundException(STUDY_NOT_FOUND_CODE, "Radiology study not found"));
        orderService.requireOrder(study.getRadiologyOrderId());
        return study;
    }

    private RadiologyModality requireModality(UUID modalityId) {
        return modalityRepository.findById(modalityId).orElseThrow(
                () -> new ResourceNotFoundException("RADIOLOGY_MODALITY_NOT_FOUND", "Radiology modality not found"));
    }
}