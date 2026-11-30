package com.hms.modules.laboratory.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.catalog.MasterRecordStatus;
import com.hms.common.code.ServiceCodeService;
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
    private final ServiceCodeService serviceCodes;

    public LabTestMasterService(LabTestMasterRepository repository,
            AuthorizationService authorizationService,
            AuditService auditService,
            com.hms.modules.laboratory.repository.SampleTypeRepository sampleTypeRepository,
            org.springframework.jdbc.core.JdbcTemplate jdbc,
            ServiceCodeService serviceCodes) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.sampleTypeRepository = sampleTypeRepository;
        this.jdbc = jdbc;
        this.serviceCodes = serviceCodes;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabTestMasterResponse> list(String status, int page, int size) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "DOCTOR", "RECEPTIONIST",
                "LABORATORY_STAFF");
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        String selectedStatus = normalizeFilter(status);
        Page<LabTestMaster> results = authorizationService.hasRole("HOSPITAL_OWNER")
                ? repository.findForOwner(organizationId, selectedStatus, pageRequest)
                : repository.findForBranch(organizationId, authorizationService.requireBranchId(), selectedStatus, pageRequest);
        return PageResponse.from(results, LabTestMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LabTestMasterResponse get(UUID id) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "DOCTOR", "RECEPTIONIST",
                "LABORATORY_STAFF");
        return LabTestMasterMapper.toResponse(require(id));
    }

    @Transactional
    public LabTestMasterResponse create(LabTestMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        UUID organizationId = authorizationService.requireOrganizationId();
        String code = serviceCodes.next("LAB");
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new ConflictException(DUPLICATE_CODE, "A lab test master with this code already exists");
        }
        validateClinicalOptions(organizationId, request);
        LabTestMaster entity = new LabTestMaster();
        validateSampleType(organizationId, request.sampleTypeId());
        LabTestMasterMapper.apply(entity, request);
        entity.setCode(code);
        entity.setCreatedBy(authorizationService.currentUserId());
        entity.setUpdatedBy(authorizationService.currentUserId());
        entity.setOrganizationId(organizationId);
        entity.setBranchId(authorizationService.requireBranchId());
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setVersion(1);
        LabTestMaster saved = repository.save(entity);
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
        for (LabTestMasterRequest request : requests) {
            if (request.name() == null || request.name().isBlank()) {
                throw new BusinessValidationException("LAB_TEST_BULK_INVALID", "Test name is required");
            }
            rejectCatalogPrice(request);
            validateClinicalOptions(organizationId, request);
            validateSampleType(organizationId, request.sampleTypeId());
        }
        Instant now = Instant.now();
        List<LabTestMaster> entities = requests.stream().map(request -> {
            LabTestMaster entity = new LabTestMaster();
            LabTestMasterMapper.apply(entity, request);
            entity.setCode(serviceCodes.next("LAB"));
            entity.setCreatedBy(authorizationService.currentUserId());
            entity.setUpdatedBy(authorizationService.currentUserId());
            entity.setOrganizationId(organizationId);
            entity.setBranchId(authorizationService.requireBranchId());
            applyDefaultStatus(entity);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            return entity;
        }).toList();
        List<LabTestMaster> saved = repository.saveAll(entities);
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
            if (entity.getDeletedAt() != null)
                throw new ConflictException("LAB_TEST_MASTER_ARCHIVED", "Archived laboratory tests cannot be edited");
            if (request.status() != null && !request.status().equals(entity.getStatus()))
                throw new ConflictException("LAB_TEST_MASTER_STATUS_WORKFLOW_REQUIRED",
                        "Use the status workflow and provide a reason");
            if (!entity.getVersion().equals(request.version())) {
                throw new BusinessValidationException("LAB_TEST_BULK_UPDATE_CONFLICT",
                        "Test " + request.id() + " has been modified by another user. Refresh and retry.");
            }
            if (request.code() != null && !request.code().isBlank()
                    && !request.code().equalsIgnoreCase(entity.getCode())) {
                throw new ConflictException("LAB_CODE_IMMUTABLE", "Laboratory service code cannot be changed");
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
            if (request.sampleTypeId() != null) {
                validateSampleType(organizationId, request.sampleTypeId());
            }
            // Apply allowed fields only
            if (request.name() != null)
                entity.setName(request.name());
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
        if (entity.getDeletedAt() != null)
            throw new ConflictException("LAB_TEST_MASTER_ARCHIVED", "Archived laboratory tests cannot be edited");
        if (request.status() != null && !request.status().equals(entity.getStatus()))
            throw new ConflictException("LAB_TEST_MASTER_STATUS_WORKFLOW_REQUIRED",
                    "Use the status workflow and provide a reason");
        if (request.code() != null && !entity.getCode().equalsIgnoreCase(request.code()))
            throw new ConflictException("LAB_CODE_IMMUTABLE", "Laboratory service code cannot be changed");
        validateClinicalOptions(entity.getOrganizationId(), request);
        validateSampleType(entity.getOrganizationId(), request.sampleTypeId());
        LabTestMasterMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(authorizationService.currentUserId());
        LabTestMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    @Transactional
    public LabTestMasterResponse delete(UUID id, String reason) {
        return setStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        LabTestMaster entity = repository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Lab test master not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "LAB_BRANCH_ACCESS_DENIED", "Laboratory service belongs to another branch");
        }
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()))) {
            throw new ConflictException(
                    "LAB_TEST_MASTER_HARD_DELETE_ARCHIVED_ONLY", "Only archived laboratory tests can be permanently deleted");
        }
        Boolean hasReferences = jdbc.queryForObject("""
                select exists(select 1 from lab_order_items where lab_test_master_id = ?)
                    or exists(select 1 from lab_package_composition_items where test_id = ?)
                    or exists(select 1 from lab_billing_service_links where test_id = ?)
                    or exists(select 1 from laboratory_price_operation_rows where test_id = ?)
                    or exists(select 1 from service_price_versions
                              where service_kind = 'LAB_TEST' and service_id = ?)
                    or exists(select 1 from lab_discounts where eligible_type = 'TEST' and eligible_id = ?)
                    or exists(select 1 from ipd_package_version_services
                              where service_type = 'LAB' and service_id = ?)
                    or exists(select 1 from ipd_package_service_deliveries
                              where service_type = 'LAB' and service_id = ?)
                    or exists(select 1 from ipd_package_consumption
                              where service_type = 'LAB' and service_id = ?)
                """, Boolean.class, id, id, id, id, id, id, id, id, id);
        if (Boolean.TRUE.equals(hasReferences)) {
            throw new ConflictException(
                    "LAB_TEST_MASTER_HARD_DELETE_HAS_DEPENDENCIES",
                    "Historical laboratory orders, packages, pricing or discounts reference this test");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_HARD_DELETED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("code", entity.getCode(), "name", entity.getName()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(entity);
        repository.flush();
    }

    @Transactional
    public LabTestMasterResponse setStatus(UUID id, String requestedStatus, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        LabTestMaster entity = repository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Lab test master not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId()))
            throw new com.hms.common.exception.AuthorizationException(
                    "LAB_BRANCH_ACCESS_DENIED", "Laboratory service belongs to another branch");
        String normalized = requestedStatus == null ? "" : requestedStatus.trim().toUpperCase(Locale.ROOT);
        if (!DEFAULT_STATUS.equals(normalized) && !INACTIVE_STATUS.equals(normalized) && !"ARCHIVED".equals(normalized)) {
            throw new BusinessValidationException("LAB_TEST_MASTER_STATUS_INVALID",
                    "Status must be ACTIVE, INACTIVE or ARCHIVED");
        }
        String oldStatus = MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt());
        if (oldStatus.equals(normalized))
            throw new ConflictException("LAB_TEST_MASTER_STATUS_UNCHANGED", "Lab test is already in the requested status");
        if (DEFAULT_STATUS.equals(normalized)) {
            validateCategory(entity.getOrganizationId(), entity.getCategoryId());
            validateSampleType(entity.getOrganizationId(), entity.getSampleTypeId());
            if (entity.getBillingUnitId() != null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                    "select count(*) from lab_billing_units where id=? and status='ACTIVE'", Integer.class,
                    entity.getBillingUnitId())))
                throw new BusinessValidationException("LAB_BILLING_UNIT_INVALID", "Select an active billing unit");
        }
        Instant now = Instant.now();
        entity.setStatus(MasterRecordStatus.stored(normalized));
        entity.setDeletedAt("ARCHIVED".equals(normalized) ? now : null);
        entity.setUpdatedAt(now);
        LabTestMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", normalized, "reason", normalizedReason)));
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
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId()))
            throw new com.hms.common.exception.AuthorizationException("LAB_BRANCH_ACCESS_DENIED", "Laboratory service belongs to another branch");
        return entity;
    }

    private void rejectCatalogPrice(LabTestMasterRequest request) {
        if (request.price() != null)
            throw new BusinessValidationException("OWNER_PRICING_REQUIRED",
                    "Catalog requests cannot set prices; the hospital owner must publish a pricing version");
    }

    private void validateSampleType(UUID organizationId, UUID sampleTypeId) {
        if (sampleTypeId != null && sampleTypeRepository
                .findForUpdateByIdAndOrganizationId(sampleTypeId, organizationId)
                .filter(type -> "ACTIVE".equals(type.getStatus()) && type.getDeletedAt() == null)
                .isEmpty()) {
            throw new BusinessValidationException("LAB_SAMPLE_TYPE_INVALID",
                    "Choose an active sample type from this hospital");
        }
    }

    private void validateClinicalOptions(UUID organizationId, LabTestMasterRequest request) {
        validateCategory(organizationId, request.categoryId());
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

    private void validateCategory(UUID organizationId, UUID categoryId) {
        if (categoryId != null && jdbc.query(
                "select id from lab_test_categories where id = ? and organization_id = ? "
                        + "and status = 'ACTIVE' and deleted_at is null for update",
                (rs, row) -> rs.getObject("id", UUID.class), categoryId, organizationId).isEmpty()) {
            throw new BusinessValidationException("LAB_TEST_CATEGORY_INVALID",
                    "Select an active category from this hospital");
        }
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? DEFAULT_STATUS : status.trim().toUpperCase(Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("LAB_TEST_MASTER_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        return reason.trim();
    }
}
