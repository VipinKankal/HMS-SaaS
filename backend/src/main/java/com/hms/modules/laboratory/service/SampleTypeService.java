package com.hms.modules.laboratory.service;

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
import com.hms.modules.laboratory.dto.request.SampleTypeRequest;
import com.hms.modules.laboratory.dto.response.SampleTypeResponse;
import com.hms.modules.laboratory.entity.SampleType;
import com.hms.modules.laboratory.mapper.SampleTypeMapper;
import com.hms.modules.laboratory.repository.SampleTypeRepository;
@Service
public class SampleTypeService {

    private static final String NOT_FOUND_CODE = "SAMPLE_TYPE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "SAMPLE_TYPE_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "SampleType";

    private final SampleTypeRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public SampleTypeService(SampleTypeRepository repository,
                             AuthorizationService authorizationService,
                             AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SampleTypeResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(SampleType::getName)));
        Page<SampleType> results = status == null || status.isBlank()
                ? repository.findByOrganizationId(organizationId, pageRequest)
                : repository.findByOrganizationIdAndStatus(organizationId, status, pageRequest);
        return PageResponse.from(results, SampleTypeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SampleTypeResponse get(UUID id) {
        SampleType entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        return SampleTypeMapper.toResponse(entity);
    }

    @Transactional
    public SampleTypeResponse create(SampleTypeRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A sample type with this code already exists");
        }
        SampleType entity = new SampleType();
        SampleTypeMapper.apply(entity, request);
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
        SampleType entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A sample type with this code already exists");
        }
        SampleTypeMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        SampleType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAMPLE_TYPE_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SampleTypeMapper.toResponse(saved);
    }

    @Transactional
    public SampleTypeResponse delete(UUID id) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        SampleType entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        SampleType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAMPLE_TYPE_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SampleTypeMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(SampleType entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private SampleType require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Sample type not found"));
    }
}
