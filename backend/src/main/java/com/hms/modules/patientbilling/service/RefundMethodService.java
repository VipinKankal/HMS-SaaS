package com.hms.modules.patientbilling.service;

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
import com.hms.modules.patientbilling.dto.request.RefundMethodRequest;
import com.hms.modules.patientbilling.dto.response.RefundMethodResponse;
import com.hms.modules.patientbilling.entity.RefundMethod;
import com.hms.modules.patientbilling.mapper.RefundMethodMapper;
import com.hms.modules.patientbilling.repository.RefundMethodRepository;
@Service
public class RefundMethodService {

    private static final String NOT_FOUND_CODE = "REFUND_METHOD_NOT_FOUND";
    private static final String DUPLICATE_CODE = "REFUND_METHOD_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String INACTIVE_STATUS = "INACTIVE";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "RefundMethod";

    private final RefundMethodRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RefundMethodService(RefundMethodRepository repository,
                               AuthorizationService authorizationService,
                               AuditService auditService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<RefundMethodResponse> list(String status, int page, int size) {
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<RefundMethod> results = status == null || status.isBlank()
                ? repository.findByOrganizationId(organizationId, pageRequest)
                : repository.findByOrganizationIdAndStatus(organizationId, status, pageRequest);
        return PageResponse.from(results, RefundMethodMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RefundMethodResponse get(UUID id) {
        UUID organizationId = authorizationService.requireOrganizationId();
        RefundMethod entity = repository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Refund method not found"));
        return RefundMethodMapper.toResponse(entity);
    }

    @Transactional
    public RefundMethodResponse create(RefundMethodRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, request.code())) {
            throw new ConflictException(DUPLICATE_CODE, "A refund method with this code already exists");
        }
        RefundMethod entity = new RefundMethod();
        RefundMethodMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RefundMethod saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "REFUND_METHOD_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RefundMethodMapper.toResponse(saved);
    }

    @Transactional
    public RefundMethodResponse update(UUID id, RefundMethodRequest request) {
        RefundMethod entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(entity.getOrganizationId(), request.code(), id)) {
            throw new ConflictException(DUPLICATE_CODE, "A refund method with this code already exists");
        }
        RefundMethodMapper.apply(entity, request);
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        RefundMethod saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "REFUND_METHOD_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RefundMethodMapper.toResponse(saved);
    }

    @Transactional
    public RefundMethodResponse delete(UUID id) {
        RefundMethod entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        entity.setStatus(INACTIVE_STATUS);
        entity.setUpdatedAt(Instant.now());
        RefundMethod saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "REFUND_METHOD_DELETE", AUDIT_ENTITY_TYPE, saved.getId()));
        return RefundMethodMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(RefundMethod entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private RefundMethod require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Refund method not found"));
    }
}
