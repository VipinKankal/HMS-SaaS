package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.service.NotificationService;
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
    private final NotificationService notifications;
    private final ServicePriceVersionRepository priceVersions;
    private final JdbcTemplate jdbc;

    public RadiologyProcedureService(RadiologyProcedureRepository repository,
                                     RadiologyProcedureCategoryRepository categoryRepository,
                                     RadiologyModalityRepository modalityRepository,
                                     AuthorizationService authorizationService,
                                     AuditService auditService,
                                     NotificationService notifications,
                                     ServicePriceVersionRepository priceVersions,
                                     JdbcTemplate jdbc) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.modalityRepository = modalityRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.notifications = notifications;
        this.priceVersions = priceVersions;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyProcedureResponse> list(String status, int page, int size) {
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(RadiologyProcedure::getName)));
        Page<RadiologyProcedure> results = status == null || status.isBlank()
                ? repository.findAll(pageRequest)
                : repository.findByStatus(status, pageRequest);
        return PageResponse.from(results, RadiologyProcedureMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RadiologyProcedureResponse get(UUID id) {
        return RadiologyProcedureMapper.toResponse(require(id));
    }

    @Transactional
    public RadiologyProcedureResponse create(RadiologyProcedureRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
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
        entity.setPrice(null);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        notifyOwnerOnCatalogChange(organizationId, null, saved.getId(), "created");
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
        Set<String> seen = new java.util.LinkedHashSet<>();
        for (RadiologyProcedureRequest request : requests) {
            if (request.name() == null || request.name().isBlank()) {
                throw new BusinessValidationException("RADIOLOGY_BULK_INVALID", "Service name is required");
            }
            if (request.code() == null || request.code().isBlank()) {
                throw new BusinessValidationException("RADIOLOGY_BULK_INVALID", "Service code is required");
            }
            rejectCatalogPrice(request);
            String normalized = request.code().trim().toUpperCase(java.util.Locale.ROOT);
            if (!seen.add(normalized)) {
                throw new ConflictException(DUPLICATE_CODE, "Duplicate service code in bulk request: " + normalized);
            }
            if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
                throw new ConflictException(DUPLICATE_CODE, "A radiology procedure with this code already exists: " + request.code());
            }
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
            entity.setPrice(null);
            entity.setOrganizationId(organizationId);
            applyDefaultStatus(entity);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            return entity;
        }).toList();
        List<RadiologyProcedure> saved = repository.saveAll(entities);
        saved.forEach(entity -> auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CREATE", AUDIT_ENTITY_TYPE, entity.getId())));
        saved.forEach(entity -> notifyOwnerOnCatalogChange(organizationId, null, entity.getId(), "created"));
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
        Set<String> seenCodes = new java.util.LinkedHashSet<>();
        List<RadiologyProcedure> entities = new java.util.ArrayList<>();
        for (RadiologyProcedureBulkUpdateRequest request : requests) {
            if (request.id() == null) {
                throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_INVALID", "Service ID is required");
            }
            if (request.version() == null) {
                throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_INVALID", "Version is required for optimistic locking");
            }
            RadiologyProcedure entity = require(request.id());
            if (!entity.getVersion().equals(request.version())) {
                throw new BusinessValidationException("RADIOLOGY_BULK_UPDATE_CONFLICT", "Service " + request.id() + " has been modified by another user. Refresh and retry.");
            }
            if (request.code() != null && !request.code().isBlank() && !request.code().equalsIgnoreCase(entity.getCode())) {
                String normalized = request.code().trim().toUpperCase(java.util.Locale.ROOT);
                if (seenCodes.contains(normalized)) {
                    throw new ConflictException(DUPLICATE_CODE, "Duplicate service code in bulk update: " + normalized);
                }
                seenCodes.add(normalized);
                if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, request.code(), request.id())) {
                    throw new ConflictException(DUPLICATE_CODE, "A radiology procedure with this code already exists: " + request.code());
                }
            }
            if (request.categoryId() != null) {
                requireCategory(request.categoryId(), organizationId);
            }
            if (request.modalityId() != null) {
                requireModality(request.modalityId(), organizationId);
            }
            if (request.name() != null) entity.setName(request.name());
            if (request.code() != null) entity.setCode(request.code());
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
        saved.forEach(entity -> notifyOwnerOnCatalogChange(organizationId, null, entity.getId(), "bulk updated"));
        return saved.stream().map(RadiologyProcedureMapper::toResponse).toList();
    }

    @Transactional
    public RadiologyProcedureResponse update(UUID id, RadiologyProcedureRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        rejectCatalogPrice(request);
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure with this code already exists");
        }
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
        notifyOwnerOnCatalogChange(entity.getOrganizationId(), null, saved.getId(), "updated");
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureResponse delete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        notifyOwnerOnCatalogChange(entity.getOrganizationId(), null, saved.getId(), "deactivated");
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureResponse setStatus(UUID id, String status) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        if (status == null || !("ACTIVE".equalsIgnoreCase(status) || "INACTIVE".equalsIgnoreCase(status))) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "RADIOLOGY_PROCEDURE_STATUS_INVALID", "status must be ACTIVE or INACTIVE");
        }
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(status.toUpperCase(java.util.Locale.ROOT));
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        notifyOwnerOnCatalogChange(entity.getOrganizationId(), null, saved.getId(), "status changed to " + entity.getStatus());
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
        RadiologyProcedureCategory category = categoryRepository.findById(categoryId).orElseThrow(() ->
                new ResourceNotFoundException("RADIOLOGY_PROCEDURE_CATEGORY_NOT_FOUND",
                        "Radiology procedure category not found"));
        authorizationService.requireOrganizationMatch(category.getOrganizationId());
    }

    private void requireModality(UUID modalityId, UUID organizationId) {
        RadiologyModality modality = modalityRepository.findById(modalityId).orElseThrow(() ->
                new ResourceNotFoundException("RADIOLOGY_MODALITY_NOT_FOUND",
                        "Radiology modality not found"));
        authorizationService.requireOrganizationMatch(modality.getOrganizationId());
    }

    private static void applyDefaultStatus(RadiologyProcedure entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private void notifyOwnerOnCatalogChange(UUID organizationId, UUID branchId, UUID serviceId, String action) {
        String eventKey = "radiology-catalog:" + serviceId + ":" + action;
        if (jdbc.update("insert into radiology_catalog_events(event_key) values(?) on conflict do nothing", eventKey) == 0) {
            return;
        }
        List<UUID> owners = jdbc.query("""
                select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
                where ur.organization_id=? and ur.status='ACTIVE' and r.code='HOSPITAL_OWNER'
                """, (rs, row) -> rs.getObject(1, UUID.class), organizationId);
        for (UUID owner : owners) {
            notifications.enqueue(new com.hms.modules.notification.event.NotificationEvent(
                    organizationId, branchId, owner, null, "RADIOLOGY_CATALOG_CHANGED", "IN_APP", null, null,
                    java.util.Map.of("path", "/hospital-owner/service-pricing"), "Radiology catalog updated",
                    "A radiology service was " + action + ". Review radiology pricing.", null));
        }
    }

    private RadiologyProcedure require(UUID id) {
        RadiologyProcedure entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return entity;
    }

}
