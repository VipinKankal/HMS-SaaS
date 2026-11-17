package com.hms.modules.master.service;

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
import com.hms.modules.master.dto.request.ServiceMasterRequest;
import com.hms.modules.master.dto.response.ServiceMasterResponse;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.mapper.ServiceMasterMapper;
import com.hms.modules.master.repository.ServiceMasterRepository;

@Service
public class ServiceMasterService {

    private static final String NOT_FOUND_CODE = "SERVICE_MASTER_NOT_FOUND";
    private static final String DUPLICATE_CODE = "SERVICE_MASTER_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "MASTER";
    private static final String AUDIT_ENTITY_TYPE = "ServiceMaster";

    private final ServiceMasterRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public ServiceMasterService(ServiceMasterRepository repository,
            AuthorizationService authorizationService,
            AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ServiceMasterResponse> list(String status, UUID departmentId, int page, int size) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<ServiceMaster> results = repository.search(authorizationService.requireOrganizationId(),
                authorizationService.requireBranchId(), status == null || status.isBlank() ? null : status,
                departmentId, pageRequest);
        return PageResponse.from(results, ServiceMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ServiceMasterResponse get(UUID id) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        ServiceMaster entity = require(id);
        scope(entity);
        return ServiceMasterMapper.toResponse(entity);
    }

    @Transactional
    public ServiceMasterResponse create(ServiceMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A service master with this code already exists");
        }
        ServiceMaster entity = new ServiceMaster();
        ServiceMasterMapper.apply(entity, request);
        entity.setCode(request.code());
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        ServiceMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SERVICE_MASTER_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return ServiceMasterMapper.toResponse(saved);
    }

    @Transactional
    public ServiceMasterResponse update(UUID id, ServiceMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        ServiceMaster entity = require(id);
        scope(entity);
        if (!entity.getCode().equalsIgnoreCase(request.code()))
            throw new ConflictException("SERVICE_CODE_IMMUTABLE", "Service code cannot be changed");
        ServiceMasterMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        ServiceMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SERVICE_MASTER_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return ServiceMasterMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(ServiceMaster entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private ServiceMaster require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Service master not found"));
    }

    private void scope(ServiceMaster entity) {
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(entity.getBranchId()))
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED",
                    "Service belongs to another branch");
    }
}
