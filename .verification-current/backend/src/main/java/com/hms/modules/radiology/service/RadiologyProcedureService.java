package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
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
import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.modules.radiology.mapper.RadiologyProcedureMapper;
import com.hms.modules.radiology.repository.RadiologyProcedureCategoryRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
@Service
public class RadiologyProcedureService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_PROCEDURE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "RADIOLOGY_PROCEDURE_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyProcedure";

    private final RadiologyProcedureRepository repository;
    private final RadiologyProcedureCategoryRepository categoryRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RadiologyProcedureService(RadiologyProcedureRepository repository,
                                     RadiologyProcedureCategoryRepository categoryRepository,
                                     AuthorizationService authorizationService,
                                     AuditService auditService) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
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
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure with this code already exists");
        }
        if (request.categoryId() != null) {
            requireCategory(request.categoryId(), organizationId);
        }
        RadiologyProcedure entity = new RadiologyProcedure();
        RadiologyProcedureMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureResponse update(UUID id, RadiologyProcedureRequest request) {
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure with this code already exists");
        }
        if (request.categoryId() != null) {
            requireCategory(request.categoryId(), entity.getOrganizationId());
        }
        RadiologyProcedureMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureResponse delete(UUID id) {
        RadiologyProcedure entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedure saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureMapper.toResponse(saved);
    }

    private void requireCategory(UUID categoryId, UUID organizationId) {
        RadiologyProcedureCategory category = categoryRepository.findById(categoryId).orElseThrow(() ->
                new ResourceNotFoundException("RADIOLOGY_PROCEDURE_CATEGORY_NOT_FOUND",
                        "Radiology procedure category not found"));
        authorizationService.requireOrganizationMatch(category.getOrganizationId());
    }

    private static void applyDefaultStatus(RadiologyProcedure entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RadiologyProcedure require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure not found"));
    }
}