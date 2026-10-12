package com.hms.laboratory;

import com.hms.audit.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class LabTestMasterService {

    private static final String NOT_FOUND_CODE = "LAB_TEST_MASTER_NOT_FOUND";
    private static final String DUPLICATE_CODE = "LAB_TEST_MASTER_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabTestMaster";

    private final LabTestMasterRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public LabTestMasterService(LabTestMasterRepository repository,
                                AuthorizationService authorizationService,
                                AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabTestMasterResponse> list(String status, int page, int size) {
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<LabTestMaster> results = status == null || status.isBlank()
                ? repository.findAll(pageRequest)
                : repository.findByStatus(status, pageRequest);
        return PageResponse.from(results, LabTestMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LabTestMasterResponse get(UUID id) {
        return LabTestMasterMapper.toResponse(require(id));
    }

    @Transactional
    public LabTestMasterResponse create(LabTestMasterRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A lab test master with this code already exists");
        }
        LabTestMaster entity = new LabTestMaster();
        LabTestMasterMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        LabTestMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    @Transactional
    public LabTestMasterResponse update(UUID id, LabTestMasterRequest request) {
        LabTestMaster entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A lab test master with this code already exists");
        }
        LabTestMasterMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        LabTestMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    @Transactional
    public LabTestMasterResponse delete(UUID id) {
        LabTestMaster entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        LabTestMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_TEST_MASTER_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return LabTestMasterMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(LabTestMaster entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private LabTestMaster require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Lab test master not found"));
    }
}