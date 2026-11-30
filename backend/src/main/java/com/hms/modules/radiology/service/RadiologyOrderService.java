package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.mapper.RadiologyOrderMapper;
import com.hms.modules.radiology.policy.RadiologyOrderStatusTransitionPolicy;
import com.hms.modules.radiology.repository.RadiologyOrderRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
@Service
public class RadiologyOrderService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_ORDER_NOT_FOUND";
    private static final String PERMISSION_ORDER_CREATE = "RADIOLOGY_ORDER_CREATE";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyOrder";
    private static final String SEQUENCE_TYPE = "RADIOLOGY_ORDER";
    private static final String ACCESSION_PREFIX = "RAD-";
    private static final String STATUS_ORDERED = "ORDERED";

    private final RadiologyOrderRepository repository;
    private final RadiologyProcedureRepository procedureRepository;
    private final RadiologyOrderStatusTransitionPolicy transitionPolicy;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public RadiologyOrderService(RadiologyOrderRepository repository,
                                 RadiologyProcedureRepository procedureRepository,
                                 RadiologyOrderStatusTransitionPolicy transitionPolicy,
                                 NumberingService numberingService,
                                 AuthorizationService authorizationService,
                                 AuditService auditService) {
        this.repository = repository;
        this.procedureRepository = procedureRepository;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyOrderResponse> list(UUID patientId, UUID procedureId, String status,
                                                     int page, int size) {
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RadiologyOrder> results = repository.search(patientId, procedureId, status, branchId, pageRequest);
        return PageResponse.from(results, RadiologyOrderMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public RadiologyOrderResponse get(UUID id) {
        RadiologyOrder order = require(id);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        if (branchId != null && !branchId.equals(order.getBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology order not found");
        }
        return RadiologyOrderMapper.toResponse(order);
    }

    @Transactional
    public RadiologyOrderResponse create(RadiologyOrderRequest request) {
        authorizationService.requirePermission(PERMISSION_ORDER_CREATE);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        RadiologyProcedure procedure = procedureRepository.findForUpdate(request.procedureId()).orElseThrow(() ->
                new ResourceNotFoundException("RADIOLOGY_PROCEDURE_NOT_FOUND", "Radiology procedure not found"));
        authorizationService.requireOrganizationMatch(procedure.getOrganizationId());
        if (!"ACTIVE".equals(procedure.getStatus()) || procedure.getDeletedAt() != null)
            throw new BusinessValidationException("RADIOLOGY_PROCEDURE_INACTIVE",
                    "Inactive or archived radiology services cannot be ordered");
        if (procedure.getBranchId() != null && !branchId.equals(procedure.getBranchId()))
            throw new ResourceNotFoundException("RADIOLOGY_PROCEDURE_NOT_FOUND", "Radiology procedure not found");

        RadiologyOrder entity = new RadiologyOrder();
        RadiologyOrderMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setStatus(STATUS_ORDERED);
        entity.setOrderedBy(request.orderedBy() != null ? request.orderedBy() : authorizationService.currentUserId());
        entity.setAccessionNumber(numberingService.next(SEQUENCE_TYPE, organizationId, branchId, ACCESSION_PREFIX));
        Instant now = Instant.now();
        entity.setOrderedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyOrder saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_ORDER_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return RadiologyOrderMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyOrderResponse advanceStatus(UUID id, String requestedStatus) {
        RadiologyOrder entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        transitionPolicy.validate(entity.getStatus(), requestedStatus);
        entity.setStatus(requestedStatus);
        entity.setUpdatedAt(Instant.now());
        RadiologyOrder saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_ORDER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return RadiologyOrderMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyOrder requireOrder(UUID id) {
        RadiologyOrder order = require(id);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        return order;
    }

    private RadiologyOrder require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology order not found"));
    }
}