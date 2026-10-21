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
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(ServiceMaster::getName)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<ServiceMaster> results;
        if (hasStatus && departmentId != null) {
            results = repository.findByStatusAndDepartmentId(status, departmentId, pageRequest);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageRequest);
        } else if (departmentId != null) {
            results = repository.findByDepartmentId(departmentId, pageRequest);
        } else {
            results = repository.findAll(pageRequest);
        }
        return PageResponse.from(results, ServiceMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ServiceMasterResponse get(UUID id) {
        return ServiceMasterMapper.toResponse(require(id));
    }

    @Transactional
    public ServiceMasterResponse create(ServiceMasterRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A service master with this code already exists");
        }
        ServiceMaster entity = new ServiceMaster();
        ServiceMasterMapper.apply(entity, request);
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
        ServiceMaster entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(
                entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE,
                    "A service master with this code already exists");
        }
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
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Service master not found"));
    }
}
