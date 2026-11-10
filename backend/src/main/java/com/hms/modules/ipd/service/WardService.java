package com.hms.modules.ipd.service;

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
import com.hms.modules.ipd.dto.request.WardRequest;
import com.hms.modules.ipd.dto.response.WardResponse;
import com.hms.modules.ipd.entity.Ward;
import com.hms.modules.ipd.mapper.WardMapper;
import com.hms.modules.ipd.repository.WardRepository;
@Service
public class WardService {

    private static final String NOT_FOUND_CODE = "WARD_NOT_FOUND";
    private static final String DUPLICATE_CODE = "WARD_CODE_ALREADY_EXISTS";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "IPD";
    private static final String AUDIT_ENTITY_TYPE = "Ward";

    private final WardRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public WardService(WardRepository repository,
                       AuthorizationService authorizationService,
                       AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<WardResponse> list(UUID branchId, String status, int page, int size) {
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC,
                PropertyPaths.path((Ward ward) -> ward.getName())));
        if (authorizationService.hasRole("HOSPITAL_ADMIN")) {
            UUID assigned = authorizationService.requireBranchId();
            if (branchId != null && !assigned.equals(branchId))
                throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Ward belongs to another branch");
            return PageResponse.from(repository.searchByOrgAndBranch(
                    authorizationService.requireOrganizationId(), assigned,
                    status == null || status.isBlank() ? null : status, pageable), WardMapper::toResponse);
        }
        boolean hasStatus = status != null && !status.isBlank();
        Page<Ward> results;
        if (branchId != null && hasStatus) {
            results = repository.findByBranchIdAndStatus(branchId, status, pageable);
        } else if (branchId != null) {
            results = repository.findByBranchId(branchId, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, WardMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public WardResponse get(UUID id) {
        Ward entity = require(id);
        scope(entity);
        return WardMapper.toResponse(entity);
    }

    @Transactional
    public WardResponse create(WardRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (repository.existsByBranchIdAndCodeIgnoreCase(branchId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A ward with this code already exists in the branch");
        }
        Ward entity = new Ward();
        WardMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setCreatedBy(authorizationService.currentUserId());
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Ward saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return WardMapper.toResponse(saved);
    }

    @Transactional
    public WardResponse update(UUID id, WardRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        Ward entity = require(id);
        scope(entity);
        if (repository.existsByBranchIdAndCodeIgnoreCaseAndIdNot(
                entity.getBranchId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A ward with this code already exists in the branch");
        }
        WardMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        Ward saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "WARD_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return WardMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(Ward entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private Ward require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Ward not found"));
    }

    private void scope(Ward ward) {
        authorizationService.requireOrganizationMatch(ward.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(ward.getBranchId()))
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Ward belongs to another branch");
    }
}
