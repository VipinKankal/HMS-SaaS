package com.hms.modules.laboratory.service;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabSampleRequest;
import com.hms.modules.laboratory.dto.response.LabSampleResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabSample;
import com.hms.modules.laboratory.mapper.LabSampleMapper;
import com.hms.modules.laboratory.repository.LabSampleRepository;

@Service
public class LabSampleService {

    private static final String SAMPLE_NOT_FOUND_CODE = "LAB_SAMPLE_NOT_FOUND";
    private static final String REJECT_REASON_REQUIRED_CODE = "LAB_SAMPLE_REJECT_REASON_REQUIRED";
    private static final String SAMPLE_CLOSED_CODE = "LAB_SAMPLE_CLOSED";
    private static final String COLLECTED_STATUS = "COLLECTED";
    private static final String RECEIVED_STATUS = "RECEIVED";
    private static final String REJECTED_STATUS = "REJECTED";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabSample";

    private final LabSampleRepository repository;
    private final LabOrderService orderService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public LabSampleService(LabSampleRepository repository,
            LabOrderService orderService,
            AuthorizationService authorizationService,
            AuditService auditService) {
        this.repository = repository;
        this.orderService = orderService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<LabSampleResponse> listByOrder(UUID labOrderId) {
        authorizationService.requirePermission("LAB_ORDER_VIEW");
        LabOrder order = orderService.requireOrder(labOrderId);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        return repository.findByLabOrderId(labOrderId).stream()
                .map(LabSampleMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<LabSampleResponse> list(UUID labOrderId, String status, int page, int size) {
        authorizationService.requirePermission("LAB_ORDER_VIEW");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return PageResponse.from(
                repository.search(organizationId, branchId, labOrderId, blankToNull(status), pageable),
                LabSampleMapper::toResponse);
    }

    @Transactional
    public LabSampleResponse markCollected(UUID sampleId) {
        authorizationService.requirePermission("LAB_ORDER_CREATE");
        LabSample entity = require(sampleId);
        LabOrder order = orderService.requireOrder(entity.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        if (RECEIVED_STATUS.equals(entity.getStatus()) || REJECTED_STATUS.equals(entity.getStatus())) {
            throw new ConflictException(SAMPLE_CLOSED_CODE, "A received or rejected sample cannot be collected");
        }
        if (!COLLECTED_STATUS.equals(entity.getStatus())) {
            entity.setStatus(COLLECTED_STATUS);
        }
        if (entity.getCollectedAt() == null) {
            entity.setCollectedAt(Instant.now());
        }
        entity.setCollectedBy(authorizationService.currentUserId());
        entity.setUpdatedAt(Instant.now());
        LabSample saved = repository.save(entity);
        orderService.advanceWorkflowStage(order, "SAMPLE_COLLECTED");
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_SAMPLE_COLLECTED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return LabSampleMapper.toResponse(saved);
    }

    @Transactional
    public LabSampleResponse collect(UUID labOrderId, LabSampleRequest request) {
        authorizationService.requirePermission("LAB_ORDER_CREATE");
        LabOrder order = orderService.requireOrder(labOrderId);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        Instant now = Instant.now();
        LabSample entity = new LabSample();
        entity.setLabOrderId(order.getId());
        entity.setSampleTypeId(request.sampleTypeId());
        String barcode = request.barcode() == null || request.barcode().isBlank()
                ? "SMP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
                : request.barcode();
        entity.setBarcode(barcode);
        entity.setStatus(COLLECTED_STATUS);
        entity.setCollectedAt(request.collectedAt() != null ? request.collectedAt() : now);
        entity.setCollectedBy(
                request.collectedBy() != null ? request.collectedBy() : authorizationService.currentUserId());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        LabSample saved = repository.save(entity);
        orderService.advanceWorkflowStage(order, "SAMPLE_COLLECTED");
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_SAMPLE_COLLECTED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return LabSampleMapper.toResponse(saved);
    }

    @Transactional
    public LabSampleResponse receive(UUID sampleId) {
        authorizationService.requirePermission("LAB_ORDER_CREATE");
        LabSample entity = require(sampleId);
        LabOrder order = orderService.requireOrder(entity.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        if (!COLLECTED_STATUS.equals(entity.getStatus())) {
            throw new ConflictException(SAMPLE_CLOSED_CODE, "Only a collected sample can be received");
        }
        entity.setStatus(RECEIVED_STATUS);
        entity.setReceivedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        LabSample saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_SAMPLE_RECEIVED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return LabSampleMapper.toResponse(saved);
    }

    @Transactional
    public LabSampleResponse reject(UUID sampleId, String reason) {
        authorizationService.requirePermission("LAB_ORDER_CREATE");
        if (reason == null || reason.isBlank()) {
            throw new BusinessValidationException(REJECT_REASON_REQUIRED_CODE,
                    "A rejection reason is required");
        }
        LabSample entity = require(sampleId);
        LabOrder order = orderService.requireOrder(entity.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        if (REJECTED_STATUS.equals(entity.getStatus())) {
            throw new InvalidStateTransitionException("Invalid lab sample status transition");
        }
        entity.setStatus(REJECTED_STATUS);
        entity.setRejectedAt(Instant.now());
        entity.setRejectionReason(reason);
        entity.setUpdatedAt(Instant.now());
        LabSample saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_SAMPLE_REJECTED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return LabSampleMapper.toResponse(saved);
    }

    private LabSample require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(SAMPLE_NOT_FOUND_CODE, "Lab sample not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
