package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.modules.radiology.mapper.RadiologyModalityMapper;
import com.hms.modules.radiology.repository.RadiologyModalityRepository;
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
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RadiologyModalityService(RadiologyModalityRepository repository,
                                    AuthorizationService authorizationService,
                                    AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyModalityResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<RadiologyModality> results;
        if (organizationId != null && branchId != null) {
            results = repository.findByOrganizationIdAndBranchIdAndStatus(
                    organizationId, branchId, status == null || status.isBlank() ? DEFAULT_STATUS : status, pageRequest);
        } else {
            results = status == null || status.isBlank()
                    ? repository.findAll(pageRequest)
                    : repository.findByStatus(status, pageRequest);
        }
        return PageResponse.from(results, RadiologyModalityMapper::toResponse);
    }

    @Transactional
    public RadiologyModalityResponse create(RadiologyModalityRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())
                || repository.existsByOrganizationIdAndBranchIdAndCodeIgnoreCase(
                        organizationId, branchId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology modality with this code already exists");
        }
        RadiologyModality entity = new RadiologyModality();
        RadiologyModalityMapper.apply(entity, request);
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
        RadiologyModality entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndBranchIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), entity.getBranchId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A radiology modality with this code already exists");
        }
        RadiologyModalityMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RadiologyModality saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_MODALITY_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyModalityMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyModalityResponse delete(UUID id) {
        RadiologyModality entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        RadiologyModality saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "RADIOLOGY_MODALITY_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RadiologyModalityMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(RadiologyModality entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RadiologyModality require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology modality not found"));
    }
}
