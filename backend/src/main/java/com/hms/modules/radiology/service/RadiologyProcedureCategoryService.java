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
import com.hms.modules.radiology.dto.request.RadiologyProcedureCategoryRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureCategoryResponse;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.modules.radiology.mapper.RadiologyProcedureCategoryMapper;
import com.hms.modules.radiology.repository.RadiologyProcedureCategoryRepository;
@Service
public class RadiologyProcedureCategoryService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_PROCEDURE_CATEGORY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "RADIOLOGY_PROCEDURE_CATEGORY_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyProcedureCategory";

    private final RadiologyProcedureCategoryRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RadiologyProcedureCategoryService(RadiologyProcedureCategoryRepository repository,
                                             AuthorizationService authorizationService,
                                             AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyProcedureCategoryResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(RadiologyProcedureCategory::getName)));
        Page<RadiologyProcedureCategory> results = (status == null || status.isBlank())
                ? repository.findByOrganizationId(organizationId, pageRequest)
                : repository.findByOrganizationIdAndStatus(organizationId, status, pageRequest);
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
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure category with this code already exists");
        }
        RadiologyProcedureCategory entity = new RadiologyProcedureCategory();
        RadiologyProcedureCategoryMapper.apply(entity, request);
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
        RadiologyProcedureCategory entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology procedure category with this code already exists");
        }
        RadiologyProcedureCategoryMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedureCategory saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CATEGORY_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureCategoryMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyProcedureCategoryResponse delete(UUID id) {
        RadiologyProcedureCategory entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        RadiologyProcedureCategory saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_PROCEDURE_CATEGORY_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyProcedureCategoryMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(RadiologyProcedureCategory entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RadiologyProcedureCategory require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology procedure category not found"));
    }
}