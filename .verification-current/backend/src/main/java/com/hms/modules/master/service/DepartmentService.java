package com.hms.modules.master.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.dto.request.DepartmentRequest;
import com.hms.modules.master.dto.request.DepartmentStatusRequest;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.entity.Department;
import com.hms.modules.master.mapper.DepartmentMapper;
import com.hms.modules.master.repository.DepartmentRepository;
@Service
public class DepartmentService {

    private static final String NOT_FOUND_CODE = "DEPARTMENT_NOT_FOUND";
    private static final String DUPLICATE_CODE = "DEPARTMENT_CODE_CONFLICT";
    private static final String BRANCH_REQUIRED_CODE = "BRANCH_ID_REQUIRED";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "MASTER";
    private static final String AUDIT_ENTITY_TYPE = "Department";

    private final DepartmentRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public DepartmentService(DepartmentRepository repository,
                             AuthorizationService authorizationService,
                             AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> list(UUID branchId, String status, int page, int size) {
        if (branchId == null) {
            throw new BusinessValidationException(BRANCH_REQUIRED_CODE,
                    "The branchId query parameter is required");
        }
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Department::getName)));
        Page<Department> results = status == null || status.isBlank()
                ? repository.findByBranchId(branchId, pageRequest)
                : repository.findByBranchIdAndStatus(branchId, status, pageRequest);
        return PageResponse.from(results, DepartmentMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DepartmentResponse get(UUID id) {
        return DepartmentMapper.toResponse(require(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (repository.existsByBranchIdAndCodeIgnoreCase(branchId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A department with this code already exists in the branch");
        }
        Department entity = new Department();
        DepartmentMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse update(UUID id, DepartmentRequest request) {
        Department entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByBranchIdAndCodeIgnoreCaseAndIdNot(
                entity.getBranchId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A department with this code already exists in the branch");
        }
        DepartmentMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse delete(UUID id) {
        Department entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse changeStatus(UUID id, DepartmentStatusRequest request) {
        Department entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        String status = request.status() == null ? null : request.status().trim().toUpperCase(java.util.Locale.ROOT);
        if (!DEFAULT_STATUS.equals(status) && !INACTIVE_STATUS.equals(status)) {
            throw new BusinessValidationException("DEPARTMENT_STATUS_INVALID", "Status must be ACTIVE or INACTIVE");
        }
        entity.setStatus(status);
        entity.setUpdatedAt(Instant.now());
        Department saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DEPARTMENT_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId()));
        return DepartmentMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(Department entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private Department require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Department not found"));
    }
}
