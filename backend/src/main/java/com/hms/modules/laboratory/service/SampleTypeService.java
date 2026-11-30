package com.hms.modules.laboratory.service;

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
import com.hms.common.code.ServiceCodeService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.SampleTypeRequest;
import com.hms.modules.laboratory.dto.response.SampleTypeResponse;
import com.hms.modules.laboratory.entity.SampleType;
import com.hms.modules.laboratory.mapper.SampleTypeMapper;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.laboratory.repository.SampleTypeRepository;
import org.springframework.jdbc.core.JdbcTemplate;

@Service
public class SampleTypeService {

    private static final String NOT_FOUND_CODE = "SAMPLE_TYPE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "SAMPLE_TYPE_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "SampleType";

    private final SampleTypeRepository repository;
    private final LabTestMasterRepository labTests;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final ServiceCodeService serviceCodes;
    private final JdbcTemplate jdbc;

    public SampleTypeService(SampleTypeRepository repository,
            LabTestMasterRepository labTests,
            AuthorizationService authorizationService,
            AuditService auditService,
            ServiceCodeService serviceCodes,
            JdbcTemplate jdbc) {
        this.repository = repository;
        this.labTests = labTests;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.serviceCodes = serviceCodes;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<SampleTypeResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<SampleType> results = repository.searchByStatus(organizationId, normalizeFilter(status), pageRequest);
        return PageResponse.from(results, SampleTypeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SampleTypeResponse get(UUID id) {
        SampleType entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (entity.getDeletedAt() != null)
            throw new ConflictException("SAMPLE_TYPE_ARCHIVED", "Archived sample types cannot be edited");
        return SampleTypeMapper.toResponse(entity);
    }

    @Transactional
    public SampleTypeResponse create(SampleTypeRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        String code = request.code() == null || request.code().isBlank()
                ? nextCode()
                : request.code().trim();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new ConflictException(DUPLICATE_CODE, "A sample type with this code already exists");
        }
        SampleType entity = new SampleType();
        SampleTypeMapper.apply(entity, request);
        entity.setCode(code);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        SampleType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAMPLE_TYPE_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SampleTypeMapper.toResponse(saved);
    }

    @Transactional
    public SampleTypeResponse update(UUID id, SampleTypeRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        SampleType entity = repository.findForUpdateByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Sample type not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (entity.getDeletedAt() != null)
            throw new ConflictException("SAMPLE_TYPE_ARCHIVED", "Archived sample types cannot be edited");
        String currentStatus = MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt());
        String requestedStatus = request.status() == null || request.status().isBlank()
                ? DEFAULT_STATUS : request.status().trim().toUpperCase(java.util.Locale.ROOT);
        if (!currentStatus.equals(requestedStatus))
            throw new ConflictException("SAMPLE_TYPE_STATUS_WORKFLOW_REQUIRED",
                    "Use the status workflow and provide a reason");
        String code = request.code() == null || request.code().isBlank()
                ? entity.getCode()
                : request.code().trim();
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), code, id)) {
            throw new ConflictException(DUPLICATE_CODE, "A sample type with this code already exists");
        }
        SampleTypeMapper.apply(entity, request);
        entity.setCode(code);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        SampleType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAMPLE_TYPE_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SampleTypeMapper.toResponse(saved);
    }

    @Transactional
    public SampleTypeResponse changeStatus(UUID id, String requestedStatus, String reason) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        String normalizedReason = requireReason(reason);
        UUID organizationId = authorizationService.requireOrganizationId();
        SampleType entity = repository.findForUpdateByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Sample type not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        String status = normalizeRequestedStatus(requestedStatus);
        String oldStatus = MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt());
        if (oldStatus.equals(status))
            throw new ConflictException("SAMPLE_TYPE_STATUS_UNCHANGED", "Sample type is already in the requested status");
        if (!DEFAULT_STATUS.equals(status)) {
            boolean inUse = DEFAULT_STATUS.equals(oldStatus)
                    ? labTests.existsByOrganizationIdAndSampleTypeIdAndStatusAndDeletedAtIsNull(
                            entity.getOrganizationId(), id, DEFAULT_STATUS)
                    : labTests.existsByOrganizationIdAndSampleTypeId(entity.getOrganizationId(), id);
            if (inUse) {
                throw new ConflictException("SAMPLE_TYPE_IN_USE",
                        "This sample type is referenced by laboratory tests. Reassign or deactivate them first.");
            }
        }
        Instant now = Instant.now();
        entity.setStatus(MasterRecordStatus.stored(status));
        entity.setDeletedAt("ARCHIVED".equals(status) ? now : null);
        entity.setUpdatedAt(now);
        SampleType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAMPLE_TYPE_STATUS_CHANGED", AUDIT_ENTITY_TYPE, saved.getId())
                .withSnapshot(java.util.Map.of("status", oldStatus),
                        java.util.Map.of("status", status, "reason", normalizedReason)));
        return SampleTypeMapper.toResponse(saved);
    }

    @Transactional
    public SampleTypeResponse delete(UUID id, String reason) {
        return changeStatus(id, "ARCHIVED", reason);
    }

    @Transactional
    public void hardDelete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        SampleType entity = repository.findForUpdateByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Sample type not found"));
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!"ARCHIVED".equals(MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()))) {
            throw new ConflictException(
                    "SAMPLE_TYPE_HARD_DELETE_ARCHIVED_ONLY", "Only archived sample types can be permanently deleted");
        }
        Boolean hasReferences = jdbc.queryForObject("""
                select exists(select 1 from lab_test_masters where sample_type_id = ?)
                    or exists(select 1 from lab_samples where sample_type_id = ?)
                """, Boolean.class, id, id);
        if (Boolean.TRUE.equals(hasReferences)) {
            throw new ConflictException(
                    "SAMPLE_TYPE_HARD_DELETE_HAS_DEPENDENCIES",
                    "Laboratory tests or sample history still reference this sample type");
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAMPLE_TYPE_HARD_DELETED", AUDIT_ENTITY_TYPE, id)
                .withSnapshot(java.util.Map.of("code", entity.getCode(), "name", entity.getName()),
                        java.util.Map.of("permanentDeletion", true)));
        repository.delete(entity);
        repository.flush();
    }

    private static void applyDefaultStatus(SampleType entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private SampleType require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Sample type not found"));
    }

    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED").contains(normalized))
            throw new BusinessValidationException("SAMPLE_TYPE_STATUS_INVALID",
                    "Status must be ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? DEFAULT_STATUS : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!java.util.Set.of(DEFAULT_STATUS, INACTIVE_STATUS, "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("SAMPLE_TYPE_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 500)
            throw new BusinessValidationException("REASON_REQUIRED", "A reason of 1 to 500 characters is required");
        return reason.trim();
    }

    private String nextCode() {
        if (serviceCodes == null) {
            throw new IllegalStateException("Sample type code generation is not configured");
        }
        return serviceCodes.next("LS");
    }
}
