package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.catalog.MasterRecordStatus;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.code.ServiceCodeService;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.radiology.dto.request.RadiologyProcedureCategoryRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureCategoryResponse;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.modules.radiology.mapper.RadiologyProcedureCategoryMapper;
import com.hms.modules.radiology.repository.RadiologyProcedureCategoryRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;

@Service
public class RadiologyProcedureCategoryService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_PROCEDURE_CATEGORY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "RADIOLOGY_PROCEDURE_CATEGORY_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyProcedureCategory";

    private final RadiologyProcedureCategoryRepository repository;
    private final RadiologyProcedureRepository procedures;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final ServiceCodeService serviceCodes;

    public RadiologyProcedureCategoryService(RadiologyProcedureCategoryRepository repository,
            RadiologyProcedureRepository procedures,
            AuthorizationService authorizationService,
            AuditService auditService,
            ServiceCodeService serviceCodes) {
        this.repository = repository;
        this.procedures = procedures;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.serviceCodes = serviceCodes;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyProcedureCategoryResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<RadiologyProcedureCategory> results = repository.searchByStatus(
                organizationId, normalizeFilter(status), pageRequest);
        return PageResponse.from(results, RadiologyProcedureCategoryMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RadiologyProcedureCategoryResponse get(UUID id) {
        RadiologyProcedureCategory entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return RadiologyProcedureCategoryMapper.toResponse(entity);
    }

    @Transactional
    public RadiologyProcedureCategoryResponse create(RadiologyProcedureCategoryRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        String code = request.code() == null || request.code().isBlank()
                ? serviceCodes.next("RC")
                : request.code().trim();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure category with this code already exists");
        }
        RadiologyProcedureCategory entity = new RadiologyProcedureCategory();
        RadiologyProcedureCategoryMapper.apply(entity, request);
        entity.setCode(code);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyProcedureCategory saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CATEGORY_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureCategoryMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureCategoryResponse update(UUID id, RadiologyProcedureCategoryRequest request) {
        RadiologyProcedureCategory entity = requireForUpdate(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (entity.getDeletedAt() != null)
            throw new ConflictException("RADIOLOGY_CATEGORY_ARCHIVED", "Archived categories cannot be edited");
        if (request.status() != null && !request.status().equals(entity.getStatus()))
            throw new ConflictException("RADIOLOGY_CATEGORY_STATUS_WORKFLOW_REQUIRED",
                    "Use the status workflow and provide a reason");
        String code = request.code() == null || request.code().isBlank()
                ? entity.getCode()
                : request.code().trim();
        if (!code.equalsIgnoreCase(entity.getCode())
                && repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), code, id)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure category with this code already exists");
        }
        RadiologyProcedureCategoryMapper.apply(entity, request);
        entity.setCode(code);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedureCategory saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CATEGORY_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureCategoryMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureCategoryResponse changeStatus(UUID id, String requestedStatus, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        String normalized = normalizeRequestedStatus(requestedStatus);
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        RadiologyProcedureCategory entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure category not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        String oldStatus = MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt());
        if (oldStatus.equals(normalized))
            throw new ConflictException("RADIOLOGY_CATEGORY_STATUS_UNCHANGED", "Category is already in the requested status");
        if (!DEFAULT_STATUS.equals(normalized)) {
            boolean inUse = "ARCHIVED".equals(normalized)
                    ? procedures.existsByOrganizationIdAndCategoryId(entity.getOrganizationId(), id)
                    : procedures.existsByOrganizationIdAndCategoryIdAndStatusAndDeletedAtIsNull(
                            entity.getOrganizationId(), id, DEFAULT_STATUS);
            if (inUse) {
                throw new ConflictException("RADIOLOGY_CATEGORY_IN_USE",
                        "This category is referenced by radiology services. Reassign or deactivate them first.");
            }
        }
        Instant now = Instant.now();
        entity.setStatus(MasterRecordStatus.stored(normalized));
        entity.setDeletedAt("ARCHIVED".equals(normalized) ? now : null);
        entity.setUpdatedAt(now);
        RadiologyProcedureCategory saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CATEGORY_STATUS_CHANGED", AUDIT_ENTITY_TYPE, saved.getId())
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", normalized, "reason", reason.trim())));
        return RadiologyProcedureCategoryMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureCategoryResponse delete(UUID id, String reason) {
        return changeStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        RadiologyProcedureCategory entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure category not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()))) {
            throw new ConflictException(
                    "RADIOLOGY_CATEGORY_HARD_DELETE_ARCHIVED_ONLY",
                    "Only archived radiology categories can be permanently deleted");
        }
        if (procedures.existsByOrganizationIdAndCategoryId(entity.getOrganizationId(), id)) {
            throw new ConflictException(
                    "RADIOLOGY_CATEGORY_HARD_DELETE_HAS_DEPENDENCIES",
                    "Radiology services or history still reference this category");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_CATEGORY_HARD_DELETED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("code", entity.getCode(), "name", entity.getName()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(entity);
        repository.flush();
    }

    private static void applyDefaultStatus(RadiologyProcedureCategory entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RadiologyProcedureCategory require(UUID id) {
        return repository.findById(id).orElseThrow(
                () -> new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure category not found"));
    }

    private RadiologyProcedureCategory requireForUpdate(UUID id) {
        RadiologyProcedureCategory entity = repository.findForUpdate(id).orElseThrow(
                () -> new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure category not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return entity;
    }

    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED").contains(normalized))
            throw new BusinessValidationException("RADIOLOGY_CATEGORY_STATUS_INVALID",
                    "Status must be ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? DEFAULT_STATUS : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("RADIOLOGY_CATEGORY_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }
}