package com.hms.modules.ipd.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.ipd.dto.request.AdmissionTypeRequest;
import com.hms.modules.ipd.dto.response.AdmissionTypeResponse;
import com.hms.modules.ipd.dto.response.AdmissionTypeOptionResponse;
import com.hms.modules.ipd.entity.AdmissionType;
import com.hms.modules.ipd.mapper.AdmissionTypeMapper;
import com.hms.modules.ipd.repository.AdmissionTypeRepository;
@Service
public class AdmissionTypeService {

    private static final String NOT_FOUND_CODE = "ADMISSION_TYPE_NOT_FOUND";
    private static final String DUPLICATE_CODE = "ADMISSION_TYPE_CODE_ALREADY_EXISTS";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "AdmissionType";

    private final AdmissionTypeRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public AdmissionTypeService(AdmissionTypeRepository repository,
                                AuthorizationService authorizationService,
                                AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdmissionTypeResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<AdmissionType> results = status == null || status.isBlank()
                ? repository.findByOrganizationId(organizationId, pageable)
                : repository.findByOrganizationIdAndStatus(organizationId, status, pageable);
        return PageResponse.from(results, AdmissionTypeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<AdmissionTypeOptionResponse> options() {
        authorizationService.requireOrganizationId();
        return Arrays.stream(com.hms.modules.ipd.enums.AdmissionType.values())
                .map(type -> new AdmissionTypeOptionResponse(type.name(), type.getDisplayLabel()))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdmissionTypeResponse get(UUID id) {
        return AdmissionTypeMapper.toResponse(require(id));
    }

    @Transactional
    public AdmissionTypeResponse create(AdmissionTypeRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE,
                    "An admission type with this code already exists in the organization");
        }
        AdmissionType entity = new AdmissionType();
        AdmissionTypeMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        AdmissionType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_TYPE_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return AdmissionTypeMapper.toResponse(saved);
    }

    @Transactional
    public AdmissionTypeResponse update(UUID id, AdmissionTypeRequest request) {
        AdmissionType entity = require(id);
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(
                entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "An admission type with this code already exists in the organization");
        }
        AdmissionTypeMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        AdmissionType saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "ADMISSION_TYPE_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return AdmissionTypeMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(AdmissionType entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private AdmissionType require(UUID id) {
        return repository.findByIdAndOrganizationId(id, authorizationService.requireOrganizationId()).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Admission type not found"));
    }
}
