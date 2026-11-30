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
import com.hms.common.code.ServiceCodeService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.modules.radiology.mapper.RadiologyModalityMapper;
import com.hms.modules.radiology.repository.RadiologyModalityRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
@Service
public class RadiologyModalityService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_MODALITY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "RADIOLOGY_MODALITY_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyModality";
    private static final String[] DEFAULT_MODALITIES = {"X-Ray", "CT Scan", "MRI", "Ultrasound", "Mammography", "Doppler", "PET Scan"};

    private final RadiologyModalityRepository repository;
    private final RadiologyProcedureRepository procedures;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final ServiceCodeService serviceCodes;
    private final JdbcTemplate jdbc;

    @Autowired
    public RadiologyModalityService(RadiologyModalityRepository repository,
                                    RadiologyProcedureRepository procedures,
                                    AuthorizationService authorizationService,
                                    AuditService auditService,
                                    ServiceCodeService serviceCodes,
                                    JdbcTemplate jdbc) {
        this.repository = repository;
        this.procedures = procedures;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.serviceCodes = serviceCodes;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyModalityResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<RadiologyModality> results = repository.searchByStatus(
                organizationId, branchId, normalizeFilter(status), pageRequest);
        return PageResponse.from(results, RadiologyModalityMapper::toResponse);
    }

    @Transactional
    public RadiologyModalityResponse create(RadiologyModalityRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        String code = request.code() == null || request.code().isBlank()
                ? nextCode()
                : request.code().trim();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)
                || repository.existsByOrganizationIdAndBranchIdAndCodeIgnoreCase(
                        organizationId, branchId, code)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology modality with this code already exists");
        }
        RadiologyModality entity = new RadiologyModality();
        RadiologyModalityMapper.apply(entity, request);
        entity.setCode(code);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyModality saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_MODALITY_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyModalityMapper.toResponse(saved);
    }

    @Transactional
    public void ensureDefaultModalities() {
        ensureDefaultModalities(authorizationService.requireOrganizationId(), authorizationService.requireBranchId());
    }

    private void ensureDefaultModalities(UUID organizationId, UUID branchId) {
        Instant now = Instant.now();
        for (String name : DEFAULT_MODALITIES) {
            if (repository.existsByOrganizationIdAndBranchIdAndNameIgnoreCase(organizationId, branchId, name)) continue;
            RadiologyModality entity = new RadiologyModality();
            entity.setOrganizationId(organizationId);
            entity.setBranchId(branchId);
            entity.setName(name);
            entity.setCode("MOD_" + name.toUpperCase().replaceAll("[^A-Z0-9]+", "_"));
            entity.setStatus(DEFAULT_STATUS);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            repository.save(entity);
        }
    }

    @Transactional(readOnly = true)
    public RadiologyModalityResponse get(UUID id) {
        return RadiologyModalityMapper.toResponse(require(id));
    }

    @Transactional
    public RadiologyModalityResponse update(UUID id, RadiologyModalityRequest request) {
        RadiologyModality entity = requireForUpdate(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (entity.getDeletedAt() != null)
            throw new ConflictException("RADIOLOGY_MODALITY_ARCHIVED", "Archived modalities cannot be edited");
        if (request.status() != null && !request.status().equals(entity.getStatus()))
            throw new ConflictException("RADIOLOGY_MODALITY_STATUS_WORKFLOW_REQUIRED",
                    "Use the status workflow and provide a reason");
        String code = request.code() == null || request.code().isBlank()
                ? entity.getCode()
                : request.code().trim();
        if (repository.existsByOrganizationIdAndBranchIdAndCodeIgnoreCaseAndIdNot(
                entity.getOrganizationId(), entity.getBranchId(), code, id)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology modality with this code already exists");
        }
        RadiologyModalityMapper.apply(entity, request);
        entity.setCode(code);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RadiologyModality saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_MODALITY_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyModalityMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyModalityResponse changeStatus(UUID id, String requestedStatus, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        String normalized = normalizeRequestedStatus(requestedStatus);
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        RadiologyModality entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology modality not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId()))
            throw new com.hms.common.exception.AuthorizationException(
                    "RADIOLOGY_BRANCH_DENIED", "Imaging modality belongs to another branch");
        String oldStatus = MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt());
        if (oldStatus.equals(normalized))
            throw new ConflictException("RADIOLOGY_MODALITY_STATUS_UNCHANGED", "Modality is already in the requested status");
        if (!DEFAULT_STATUS.equals(normalized)) {
            boolean inUse = "ARCHIVED".equals(normalized)
                    ? procedures.existsByOrganizationIdAndModalityId(entity.getOrganizationId(), id)
                    : procedures.existsByOrganizationIdAndModalityIdAndStatusAndDeletedAtIsNull(
                            entity.getOrganizationId(), id, DEFAULT_STATUS);
            if (inUse) {
                throw new ConflictException("RADIOLOGY_MODALITY_IN_USE",
                        "This modality is referenced by radiology services. Reassign or deactivate them first.");
            }
        }
        Instant now = Instant.now();
        entity.setStatus(MasterRecordStatus.stored(normalized));
        entity.setDeletedAt("ARCHIVED".equals(normalized) ? now : null);
        entity.setUpdatedAt(now);
        RadiologyModality saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_MODALITY_STATUS_CHANGED", AUDIT_ENTITY_TYPE, saved.getId())
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", normalized, "reason", reason.trim())));
        return RadiologyModalityMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyModalityResponse delete(UUID id, String reason) {
        return changeStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        RadiologyModality entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology modality not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "RADIOLOGY_BRANCH_DENIED", "Imaging modality belongs to another branch");
        }
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()))) {
            throw new ConflictException(
                    "RADIOLOGY_MODALITY_HARD_DELETE_ARCHIVED_ONLY",
                    "Only archived radiology modalities can be permanently deleted");
        }
        Boolean hasStudies = jdbc.queryForObject(
                "select exists(select 1 from radiology_studies where modality_id = ?)",
                Boolean.class, id);
        if (procedures.existsByOrganizationIdAndModalityId(entity.getOrganizationId(), id)
                || Boolean.TRUE.equals(hasStudies)) {
            throw new ConflictException(
                    "RADIOLOGY_MODALITY_HARD_DELETE_HAS_DEPENDENCIES",
                    "Radiology services or study history still reference this modality");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_MODALITY_HARD_DELETED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("code", entity.getCode(), "name", entity.getName()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(entity);
        repository.flush();
    }

    private static void applyDefaultStatus(RadiologyModality entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RadiologyModality require(UUID id) {
        RadiologyModality entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology modality not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "RADIOLOGY_BRANCH_DENIED", "Imaging modality belongs to another branch");
        }
        return entity;
    }

    private RadiologyModality requireForUpdate(UUID id) {
        RadiologyModality entity = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology modality not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.hasRole("HOSPITAL_OWNER") && entity.getBranchId() != null
                && !entity.getBranchId().equals(authorizationService.requireBranchId())) {
            throw new com.hms.common.exception.AuthorizationException(
                    "RADIOLOGY_BRANCH_DENIED", "Imaging modality belongs to another branch");
        }
        return entity;
    }

    private String nextCode() {
        if (serviceCodes == null) {
            throw new IllegalStateException("Radiology modality code generation is not configured");
        }
        return serviceCodes.next("RM");
    }

    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED").contains(normalized))
            throw new BusinessValidationException("RADIOLOGY_MODALITY_STATUS_INVALID",
                    "Status must be ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? DEFAULT_STATUS : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("RADIOLOGY_MODALITY_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }
}
