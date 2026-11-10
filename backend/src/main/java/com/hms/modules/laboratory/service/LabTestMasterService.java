package com.hms.modules.laboratory.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabTestMasterBulkUpdateRequest;
import com.hms.modules.laboratory.dto.request.LabTestMasterRequest;
import com.hms.modules.laboratory.dto.response.LabTestMasterResponse;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.mapper.LabTestMasterMapper;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;

@Service
public class LabTestMasterService {

    private static final String NOT_FOUND_CODE = "LAB_TEST_MASTER_NOT_FOUND";
    private static final String DUPLICATE_CODE = "LAB_TEST_MASTER_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabTestMaster";

    private final LabTestMasterRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final com.hms.modules.laboratory.repository.SampleTypeRepository sampleTypeRepository;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final com.hms.modules.notification.service.NotificationService notifications;

    public LabTestMasterService(LabTestMasterRepository repository,
            AuthorizationService authorizationService,
            AuditService auditService,
            com.hms.modules.laboratory.repository.SampleTypeRepository sampleTypeRepository,
            org.springframework.jdbc.core.JdbcTemplate jdbc,
            com.hms.modules.notification.service.NotificationService notifications) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.sampleTypeRepository = sampleTypeRepository;
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabTestMasterResponse> list(String status, int page, int size) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "DOCTOR", "RECEPTIONIST", "LAB_STAFF",
                "LAB_TECHNICIAN");
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<LabTestMaster> results = status == null || status.isBlank()
                ? repository.findByOrganizationId(organizationId, pageRequest)
                : repository.findByOrganizationIdAndStatus(organizationId, status, pageRequest);
        return PageResponse.from(results, LabTestMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LabTestMasterResponse get(UUID id) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "DOCTOR", "RECEPTIONIST", "LAB_STAFF",
                "LAB_TECHNICIAN");
        return LabTestMasterMapper.toResponse(require(id));
    }

    @Transactional
    public LabTestMasterResponse create(LabTestMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A lab test master with this code already exists");
        }
        validateClinicalOptions(organizationId, request);
        LabTestMaster entity = new LabTestMaster();
        validateSampleType(organizationId, request.sampleTypeId());
        LabTestMasterMapper.apply(entity, request);
        entity.setCreatedBy(authorizationService.currentUserId());
        entity.setUpdatedBy(authorizationService.currentUserId());
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        LabTestMaster saved = repository.save(entity);
        publishCatalogEvent(saved, "created");
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    @Transactional
    public List<LabTestMasterResponse> createBulk(List<LabTestMasterRequest> requests) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (requests == null || requests.isEmpty()) {
            throw new BusinessValidationException("LAB_TEST_BULK_INVALID", "Provide at least one laboratory test");
        }
        if (requests.size() > 500) {
            throw new BusinessValidationException("LAB_TEST_BULK_INVALID", "Bulk creation is limited to 500 tests");
        }
        Set<String> seen = new java.util.LinkedHashSet<>();
        for (LabTestMasterRequest request : requests) {
            if (request.name() == null || request.name().isBlank()) {
                throw new BusinessValidationException("LAB_TEST_BULK_INVALID", "Test name is required");
            }
            if (request.code() == null || request.code().isBlank()) {
                throw new BusinessValidationException("LAB_TEST_BULK_INVALID", "Test code is required");
            }
            rejectCatalogPrice(request);
            String normalized = request.code().trim().toUpperCase(java.util.Locale.ROOT);
            if (!seen.add(normalized)) {
                throw new ConflictException(DUPLICATE_CODE, "Duplicate test code in bulk request: " + normalized);
            }
            if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
                throw new ConflictException(DUPLICATE_CODE,
                        "A lab test with this code already exists: " + request.code());
            }
            validateSampleType(organizationId, request.sampleTypeId());
            validateClinicalOptions(organizationId, request);
        }
        Instant now = Instant.now();
        List<LabTestMaster> entities = requests.stream().map(request -> {
            LabTestMaster entity = new LabTestMaster();
            LabTestMasterMapper.apply(entity, request);
            entity.setCreatedBy(authorizationService.currentUserId());
            entity.setUpdatedBy(authorizationService.currentUserId());
            entity.setOrganizationId(organizationId);
            applyDefaultStatus(entity);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            return entity;
        }).toList();
        List<LabTestMaster> saved = repository.saveAll(entities);
        saved.forEach(entity -> publishCatalogEvent(entity, "created"));
        saved.forEach(entity -> auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_CREATE", AUDIT_ENTITY_TYPE, entity.getId())));
        return saved.stream().map(LabTestMasterMapper::toResponse).toList();
    }

    @Transactional
    public List<LabTestMasterResponse> updateBulk(List<LabTestMasterBulkUpdateRequest> requests) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (requests == null || requests.isEmpty()) {
            throw new BusinessValidationException("LAB_TEST_BULK_UPDATE_INVALID",
                    "Provide at least one laboratory test");
        }
        if (requests.size() > 500) {
            throw new BusinessValidationException("LAB_TEST_BULK_UPDATE_INVALID",
                    "Bulk update is limited to 500 tests");
        }
        Set<String> seenCodes = new java.util.LinkedHashSet<>();
        List<LabTestMaster> entities = new java.util.ArrayList<>();
        for (LabTestMasterBulkUpdateRequest request : requests) {
            if (request.id() == null) {
                throw new BusinessValidationException("LAB_TEST_BULK_UPDATE_INVALID", "Test ID is required");
            }
            if (request.version() == null) {
                throw new BusinessValidationException("LAB_TEST_BULK_UPDATE_INVALID",
                        "Version is required for optimistic locking");
            }
            LabTestMaster entity = require(request.id());
            if (!entity.getVersion().equals(request.version())) {
                throw new BusinessValidationException("LAB_TEST_BULK_UPDATE_CONFLICT",
                        "Test " + request.id() + " has been modified by another user. Refresh and retry.");
            }
            // Validate code uniqueness if code is being changed
            if (request.code() != null && !request.code().isBlank()
                    && !request.code().equalsIgnoreCase(entity.getCode())) {
                String normalized = request.code().trim().toUpperCase(java.util.Locale.ROOT);
                if (seenCodes.contains(normalized)) {
                    throw new ConflictException(DUPLICATE_CODE, "Duplicate test code in bulk update: " + normalized);
                }
                seenCodes.add(normalized);
                if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, request.code(),
                        request.id())) {
                    throw new ConflictException(DUPLICATE_CODE,
                            "A lab test with this code already exists: " + request.code());
                }
            }
            // Validate sample type if provided
            if (request.sampleTypeId() != null) {
                validateSampleType(organizationId, request.sampleTypeId());
            }
            // Validate category and billing unit if provided
            if (request.categoryId() != null || request.billingUnitId() != null) {
                UUID catId = request.categoryId() != null ? request.categoryId() : entity.getCategoryId();
                UUID billId = request.billingUnitId() != null ? request.billingUnitId() : entity.getBillingUnitId();
                LabTestMasterRequest temp = new LabTestMasterRequest(
                        entity.getName(), request.code() != null ? request.code() : entity.getCode(),
                        entity.getDescription(), request.sampleTypeId(), null, request.turnaroundMinutes(),
                        entity.getStatus(), catId, billId, request.turnaroundHours(), request.preparationInstructions(),
                        request.sampleContainer(), request.collectionMethod(), request.patientPreparation(),
                        request.fastingInstructions(), request.methodology(), request.testParameters(),
                        request.measurementUnits(), request.referenceRangeConfig(), request.criticalValuePolicy(),
                        request.reportingDepartment(), request.internalNotes());
                validateClinicalOptions(organizationId, temp);
            }
            // Apply allowed fields only
            if (request.name() != null)
                entity.setName(request.name());
            if (request.code() != null)
                entity.setCode(request.code());
            if (request.description() != null)
                entity.setDescription(request.description());
            if (request.sampleTypeId() != null)
                entity.setSampleTypeId(request.sampleTypeId());
            if (request.turnaroundMinutes() != null)
                entity.setTurnaroundMinutes(request.turnaroundMinutes());
            if (request.categoryId() != null)
                entity.setCategoryId(request.categoryId());
            if (request.billingUnitId() != null)
                entity.setBillingUnitId(request.billingUnitId());
            if (request.turnaroundHours() != null)
                entity.setTurnaroundHours(request.turnaroundHours());
            if (request.preparationInstructions() != null)
                entity.setPreparationInstructions(request.preparationInstructions());
            if (request.sampleContainer() != null)
                entity.setSampleContainer(request.sampleContainer());
            if (request.collectionMethod() != null)
                entity.setCollectionMethod(request.collectionMethod());
            if (request.patientPreparation() != null)
                entity.setPatientPreparation(request.patientPreparation());
            if (request.fastingInstructions() != null)
                entity.setFastingInstructions(request.fastingInstructions());
            if (request.methodology() != null)
                entity.setMethodology(request.methodology());
            if (request.testParameters() != null)
                entity.setTestParameters(request.testParameters());
            if (request.measurementUnits() != null)
                entity.setMeasurementUnits(request.measurementUnits());
            if (request.referenceRangeConfig() != null)
                entity.setReferenceRangeConfig(request.referenceRangeConfig());
            if (request.criticalValuePolicy() != null)
                entity.setCriticalValuePolicy(request.criticalValuePolicy());
            if (request.reportingDepartment() != null)
                entity.setReportingDepartment(request.reportingDepartment());
            if (request.internalNotes() != null)
                entity.setInternalNotes(request.internalNotes());
            if (request.status() != null)
                entity.setStatus(request.status());
            entity.setUpdatedBy(authorizationService.currentUserId());
            entity.setUpdatedAt(Instant.now());
            entity.setVersion((entity.getVersion() == null ? 1 : entity.getVersion()) + 1);
            entities.add(entity);
        }
        List<LabTestMaster> saved = repository.saveAll(entities);
        saved.forEach(entity -> publishCatalogEvent(entity, "bulk updated"));
        saved.forEach(entity -> auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_BULK_UPDATE", AUDIT_ENTITY_TYPE, entity.getId())));
        return saved.stream().map(LabTestMasterMapper::toResponse).toList();
    }

    @Transactional
    public LabTestMasterResponse update(UUID id, LabTestMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        LabTestMaster entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(),
                id)) {
            throw new ConflictException(DUPLICATE_CODE, "A lab test master with this code already exists");
        }
        validateSampleType(entity.getOrganizationId(), request.sampleTypeId());
        validateClinicalOptions(entity.getOrganizationId(), request);
        LabTestMasterMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(authorizationService.currentUserId());
        LabTestMaster saved = repository.save(entity);
        publishCatalogEvent(saved, "updated");
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    @Transactional
    public LabTestMasterResponse delete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabTestMaster entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        LabTestMaster saved = repository.save(entity);
        publishCatalogEvent(saved, "status changed");
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    @Transactional
    public LabTestMasterResponse setStatus(UUID id, String requestedStatus) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabTestMaster entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        String normalized = requestedStatus == null ? "" : requestedStatus.trim().toUpperCase(Locale.ROOT);
        if (!DEFAULT_STATUS.equals(normalized) && !INACTIVE_STATUS.equals(normalized)) {
            throw new BusinessValidationException("LAB_TEST_MASTER_STATUS_INVALID",
                    "Status must be ACTIVE or INACTIVE");
        }
        entity.setStatus(normalized);
        entity.setUpdatedAt(Instant.now());
        LabTestMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(LabTestMaster entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private LabTestMaster require(UUID id) {
        LabTestMaster entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Lab test master not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return entity;
    }

    private void rejectCatalogPrice(LabTestMasterRequest request) {
        if (request.price() != null)
            throw new BusinessValidationException("OWNER_PRICING_REQUIRED",
                    "Catalog requests cannot set prices; the hospital owner must publish a pricing version");
    }

    private void validateSampleType(UUID organizationId, UUID sampleTypeId) {
        if (sampleTypeId != null && sampleTypeRepository.findById(sampleTypeId)
                .filter(type -> organizationId.equals(type.getOrganizationId()) && "ACTIVE".equals(type.getStatus()))
                .isEmpty()) {
            throw new BusinessValidationException("LAB_SAMPLE_TYPE_INVALID",
                    "Choose an active sample type from this hospital");
        }
    }

    private void validateClinicalOptions(UUID organizationId, LabTestMasterRequest request) {
        if (request.categoryId() != null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from lab_test_categories where id=? and organization_id=? and status='ACTIVE'",
                Integer.class, request.categoryId(), organizationId))) {
            throw new BusinessValidationException("LAB_TEST_CATEGORY_INVALID",
                    "Select an active category from this hospital");
        }
        if (request.billingUnitId() != null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from lab_billing_units where id=? and status='ACTIVE'", Integer.class,
                request.billingUnitId()))) {
            throw new BusinessValidationException("LAB_BILLING_UNIT_INVALID", "Select an active billing unit");
        }
        if (request.turnaroundHours() != null && request.turnaroundHours().scale() > 2) {
            throw new BusinessValidationException("LAB_TURNAROUND_INVALID",
                    "Turnaround hours support at most two decimal places");
        }
    }

    private void publishCatalogEvent(LabTestMaster test, String action) {
        UUID organizationId = test.getOrganizationId();
        String event = "lab-catalog:" + test.getId() + ":" + test.getUpdatedAt();
        if (jdbc.update("insert into laboratory_catalog_events(event_key) values(?) on conflict do nothing",
                event) == 0)
            return;
        var owners = jdbc.query("""
                select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
                where ur.organization_id=? and ur.status='ACTIVE' and r.code='HOSPITAL_OWNER'
                """, (rs, row) -> rs.getObject(1, UUID.class), organizationId);
        for (UUID owner : owners)
            notifications.enqueue(new com.hms.modules.notification.event.NotificationEvent(
                    organizationId, null, owner, null, "LABORATORY_CATALOG_CHANGED", "IN_APP", null, null,
                    java.util.Map.of("path", "/hospital-owner/laboratory-pricing"), "Laboratory catalog updated",
                    "A laboratory test was " + action + ". Review laboratory pricing.", null));
    }
}
