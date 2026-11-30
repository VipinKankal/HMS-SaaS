package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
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
import com.hms.modules.pricing.repository.ServicePriceVersionRepository;
import com.hms.modules.radiology.dto.request.RadiologyProcedureBulkUpdateRequest;
import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.modules.radiology.mapper.RadiologyProcedureMapper;
import com.hms.modules.radiology.repository.RadiologyProcedureCategoryRepository;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.modules.radiology.repository.RadiologyModalityRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import org.springframework.jdbc.core.JdbcTemplate;
@Service
public class RadiologyProcedureService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_PROCEDURE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "RADIOLOGY_PROCEDURE_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyProcedure";
    private static final String PRICE_REJECTION_CODE = "OWNER_PRICING_REQUIRED";
    private static final String PRICE_REJECTION_MESSAGE = "Catalog requests cannot set prices; the hospital owner must publish a pricing version";
    private static final String SERVICE_KIND = "RADIOLOGY_PROCEDURE";
    private static final String PRICING_STATUS_PRICED = "PRICED";
    private static final String PRICING_STATUS_REQUIRED = "PRICING_REQUIRED";

    private final RadiologyProcedureRepository repository;
    private final RadiologyProcedureCategoryRepository categoryRepository;
    private final RadiologyModalityRepository modalityRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final ServicePriceVersionRepository priceVersions;
    private final ServiceCodeService serviceCodes;
    private final JdbcTemplate jdbc;

    public RadiologyProcedureService(RadiologyProcedureRepository repository,
                                     RadiologyProcedureCategoryRepository categoryRepository,
                                     RadiologyModalityRepository modalityRepository,
                                     AuthorizationService authorizationService,
                                     AuditService auditService,
                                     ServicePriceVersionRepository priceVersions,
                                     ServiceCodeService serviceCodes,
                                     JdbcTemplate jdbc) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.modalityRepository = modalityRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.priceVersions = priceVersions;
        this.serviceCodes = serviceCodes;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyProcedureResponse> list(String status, int page, int size) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        String selectedStatus = normalizeFilter(status);
        Page<RadiologyProcedure> results = authorizationService.hasRole("HOSPITAL_OWNER")
                ? repository.findForOwner(organizationId, selectedStatus, pageRequest)
                : repository.findForBranch(organizationId, authorizationService.requireBranchId(), selectedStatus, pageRequest);
        return PageResponse.from(results, RadiologyProcedureMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RadiologyProcedureResponse get(UUID id) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return RadiologyProcedureMapper.toResponse(entity);
    }

    @Transactional
    public RadiologyProcedureResponse create(RadiologyProcedureRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        UUID organizationId = authorizationService.requireOrganizationId();
        String code = serviceCodes.next("RAD");
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure with this code already exists");
        }
        if (request.categoryId() != null) {
            requireCategory(request.categoryId(), organizationId);
        }
        if (request.modalityId() != null) {
            requireModality(request.modalityId(), organizationId);
        }
        RadiologyProcedure entity = new RadiologyProcedure();
        RadiologyProcedureMapper.apply(entity, request);
        entity.setCode(code);
        entity.setPrice(null);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(authorizationService.requireBranchId());
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setVersion(1);
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional
    public List<RadiologyProcedureResponse> createBulk(List<RadiologyProcedureRequest> requests) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (requests == null || requests.isEmpty()) {
            throw new BusinessValidationException("RADIOLOGY_BULK_INVALID", "Provide at least one radiology service");
        }
        if (requests.size() > 500) {
            throw new BusinessValidationException("RADIOLOGY_BULK_INVALID", "Bulk creation is limited to 500 services");
        }
        for (RadiologyProcedureRequest request : requests) {
            if (request.name() == null || request.name().isBlank()) {
                throw new BusinessValidationException("RADIOLOGY_BULK_INVALID", "Service name is required");
            }
            rejectCatalogPrice(request);
            if (request.categoryId() != null) {
                requireCategory(request.categoryId(), organizationId);
            }
            if (request.modalityId() != null) {
                requireModality(request.modalityId(), organizationId);
            }
        }
        Instant now = Instant.now();
        List<RadiologyProcedure> entities = requests.stream().map(request -> {
            RadiologyProcedure entity = new RadiologyProcedure();
            RadiologyProcedureMapper.apply(entity, request);
            entity.setCode(serviceCodes.next("RAD"));
            entity.setPrice(null);
            entity.setOrganizationId(organizationId);
            entity.setBranchId(authorizationService.requireBranchId());
            applyDefaultStatus(entity);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            entity.setVersion(1);
            return entity;
        }).toList();
        List<RadiologyProcedure> saved = repository.saveAll(entities);
        saved.forEach(entity -> auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CREATE", AUDIT_ENTITY_TYPE, entity.getId())));
        return saved.stream().map(RadiologyProcedureMapper::toResponse).toList();
    }

    @Transactional
    public List<RadiologyProcedureResponse> updateBulk(List<RadiologyProcedureBulkUpdateRequest> requests) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (requests == null || requests.isEmpty()) {
            throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_INVALID", "Provide at least one radiology service");
        }
        if (requests.size() > 500) {
            throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_INVALID", "Bulk update is limited to 500 services");
        }
        List<RadiologyProcedure> entities = new java.util.ArrayList<>();
        for (RadiologyProcedureBulkUpdateRequest request : requests) {
            if (request.id() == null) {
                throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_INVALID", "Service ID is required");
            }
            if (request.version() == null) {
                throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_INVALID", "Version is required for optimistic locking");
            }
            RadiologyProcedure entity = require(request.id());
            if (entity.getDeletedAt() != null)
                throw new ConflictException("RADIOLOGY_PROCEDURE_ARCHIVED", "Archived services cannot be edited");
            if (request.status() != null && !request.status().equals(entity.getStatus()))
                throw new ConflictException("RADIOLOGY_STATUS_WORKFLOW_REQUIRED", "Use the status workflow and provide a reason");
            if (!entity.getVersion().equals(request.version())) {
                throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_CONFLICT", "Service " + request.id() + " has been modified by another user. Refresh and retry.");
            }
            if (request.code() != null && !request.code().isBlank() && !request.code().equalsIgnoreCase(entity.getCode())) {
                throw new ConflictException("RADIOLOGY_CODE_IMMUTABLE", "Radiology service code cannot be changed");
            }
            if (request.categoryId() != null) {
                requireCategory(request.categoryId(), organizationId);
            }
            if (request.modalityId() != null) {
                requireModality(request.modalityId(), organizationId);
            }
            if (request.name() != null) entity.setName(request.name());
            if (request.categoryId() != null) entity.setCategoryId(request.categoryId());
            if (request.modalityId() != null) entity.setModalityId(request.modalityId());
            if (request.bodyPart() != null) entity.setBodyPart(request.bodyPart());
            if (request.imagingProtocol() != null) entity.setImagingProtocol(request.imagingProtocol());
            if (request.contrastRequirement() != null) entity.setContrastRequirement(request.contrastRequirement());
            if (request.patientPreparation() != null) entity.setPatientPreparation(request.patientPreparation());
            if (request.durationMinutes() != null) entity.setDurationMinutes(request.durationMinutes());
            if (request.reportingTurnaround() != null) entity.setReportingTurnaround(request.reportingTurnaround());
            if (request.equipmentRequirements() != null) entity.setEquipmentRequirements(request.equipmentRequirements());
            if (request.reportingDepartment() != null) entity.setReportingDepartment(request.reportingDepartment());
            if (request.safetyFlags() != null) entity.setSafetyFlags(request.safetyFlags());
            if (request.eligibilityNotes() != null) entity.setEligibilityNotes(request.eligibilityNotes());
            if (request.description() != null) entity.setDescription(request.description());
            if (request.internalNotes() != null) entity.setInternalNotes(request.internalNotes());
            if (request.status() != null) entity.setStatus(request.status());
            entity.setUpdatedAt(Instant.now());
            entity.setVersion((entity.getVersion() == null ? 1 : entity.getVersion()) + 1);
            entities.add(entity);
        }
        List<RadiologyProcedure> saved = repository.saveAll(entities);
        saved.forEach(entity -> auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_BULK_UPDATE", AUDIT_ENTITY_TYPE, entity.getId())));
        return saved.stream().map(RadiologyProcedureMapper::toResponse).toList();
    }

    @Transactional
    public RadiologyProcedureResponse update(UUID id, RadiologyProcedureRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (entity.getDeletedAt() != null)
            throw new ConflictException("RADIOLOGY_PROCEDURE_ARCHIVED", "Archived services cannot be edited");
        if (request.status() != null && !request.status().equals(entity.getStatus()))
            throw new ConflictException("RADIOLOGY_STATUS_WORKFLOW_REQUIRED", "Use the status workflow and provide a reason");
        if (request.code() != null && !entity.getCode().equalsIgnoreCase(request.code()))
            throw new ConflictException("RADIOLOGY_CODE_IMMUTABLE", "Radiology service code cannot be changed");
        if (request.categoryId() != null) {
            requireCategory(request.categoryId(), entity.getOrganizationId());
        }
        if (request.modalityId() != null) {
            requireModality(request.modalityId(), entity.getOrganizationId());
        }
        BigDecimal existingPrice = entity.getPrice();
        RadiologyProcedureMapper.apply(entity, request);
        entity.setPrice(existingPrice);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureResponse delete(UUID id, String reason) {
        return setStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        RadiologyProcedure entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "RADIOLOGY_BRANCH_DENIED", "Imaging service belongs to another branch");
        }
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()))) {
            throw new ConflictException(
                    "RADIOLOGY_PROCEDURE_HARD_DELETE_ARCHIVED_ONLY",
                    "Only archived radiology services can be permanently deleted");
        }
        Boolean hasReferences = jdbc.queryForObject("""
                select exists(select 1 from radiology_orders where procedure_id = ?)
                    or exists(select 1 from radiology_studies where procedure_id = ?)
                    or exists(select 1 from service_price_versions
                              where service_kind = 'RADIOLOGY_PROCEDURE' and service_id = ?)
                    or exists(select 1 from radiology_price_operation_rows where procedure_id = ?)
                    or exists(select 1 from ipd_package_version_services
                              where service_type = 'RADIOLOGY' and service_id = ?)
                    or exists(select 1 from ipd_package_service_deliveries
                              where service_type = 'RADIOLOGY' and service_id = ?)
                    or exists(select 1 from ipd_package_consumption
                              where service_type = 'RADIOLOGY' and service_id = ?)
                """, Boolean.class, id, id, id, id, id, id, id);
        if (Boolean.TRUE.equals(hasReferences)) {
            throw new ConflictException(
                    "RADIOLOGY_PROCEDURE_HARD_DELETE_HAS_DEPENDENCIES",
                    "Radiology orders, studies, packages or pricing history reference this service");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_HARD_DELETED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(Map.of("code", entity.getCode(), "name", entity.getName()),
                        Map.of("permanentDeletion", true)));
        repository.delete(entity);
        repository.flush();
    }

    @Transactional
    public RadiologyProcedureResponse setStatus(UUID id, String status, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        String normalized = normalizeRequestedStatus(status);
        RadiologyProcedure entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId()))
            throw new com.hms.common.exception.AuthorizationException(
                    "RADIOLOGY_BRANCH_DENIED", "Imaging service belongs to another branch");
        String oldStatus = MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt());
        if (oldStatus.equals(normalized))
            throw new ConflictException("RADIOLOGY_PROCEDURE_STATUS_UNCHANGED", "Service is already in the requested status");
        if ("ACTIVE".equals(normalized)) {
            if (entity.getCategoryId() != null) {
                requireCategory(entity.getCategoryId(), entity.getOrganizationId());
            }
            if (entity.getModalityId() != null) {
                requireModality(entity.getModalityId(), entity.getOrganizationId());
            }
        }
        Instant now = Instant.now();
        entity.setStatus(MasterRecordStatus.stored(normalized));
        entity.setDeletedAt("ARCHIVED".equals(normalized) ? now : null);
        entity.setUpdatedAt(now);
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withSnapshot(Map.of("status", oldStatus),
                        Map.of("status", normalized, "reason", normalizedReason)));
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> pricingStatus(UUID id) {
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        UUID organizationId = entity.getOrganizationId();
        List<com.hms.modules.pricing.entity.ServicePriceVersion> versions = priceVersions.findByService(
                organizationId, SERVICE_KIND, id, null);
        boolean priced = versions.stream().anyMatch(v ->
                "ACTIVE".equalsIgnoreCase(v.getStatus()) || "PUBLISHED".equalsIgnoreCase(v.getStatus()));
        String status = priced ? PRICING_STATUS_PRICED : PRICING_STATUS_REQUIRED;
        return Map.of("serviceId", id, "serviceKind", SERVICE_KIND, "pricingStatus", status,
                "priceCount", versions.size());
    }

    private static void rejectCatalogPrice(RadiologyProcedureRequest request) {
        if (request.price() != null) {
            throw new BusinessValidationException(PRICE_REJECTION_CODE, PRICE_REJECTION_MESSAGE);
        }
    }

    private void requireCategory(UUID categoryId, UUID organizationId) {
        RadiologyProcedureCategory category = categoryRepository
                .findForUpdateByIdAndOrganizationId(categoryId, organizationId).orElseThrow(() ->
                new ResourceNotFoundException("RADIOLOGY_PROCEDURE_CATEGORY_NOT_FOUND",
                        "Radiology procedure category not found"));
        authorizationService.requireOrganizationMatch(category.getOrganizationId());
        if (category.getDeletedAt() != null || !"ACTIVE".equals(category.getStatus()))
            throw new BusinessValidationException("RADIOLOGY_CATEGORY_INACTIVE",
                    "Select an active radiology procedure category");
    }

    private void requireModality(UUID modalityId, UUID organizationId) {
        RadiologyModality modality = modalityRepository
                .findForUpdateByIdAndOrganizationId(modalityId, organizationId).orElseThrow(() ->
                new ResourceNotFoundException("RADIOLOGY_MODALITY_NOT_FOUND",
                        "Radiology modality not found"));
        authorizationService.requireOrganizationMatch(modality.getOrganizationId());
        if (modality.getDeletedAt() != null || !"ACTIVE".equals(modality.getStatus()))
            throw new BusinessValidationException("RADIOLOGY_MODALITY_INACTIVE",
                    "Select an active radiology modality");
    }

    private static void applyDefaultStatus(RadiologyProcedure entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RadiologyProcedure require(UUID id) {
        RadiologyProcedure entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId()))
            throw new com.hms.common.exception.AuthorizationException("RADIOLOGY_BRANCH_DENIED", "Imaging service belongs to another branch");
        return entity;
    }

    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED").contains(normalized))
            throw new BusinessValidationException("RADIOLOGY_PROCEDURE_STATUS_INVALID",
                    "Status must be ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? DEFAULT_STATUS : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("RADIOLOGY_PROCEDURE_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        return reason.trim();
    }

}
