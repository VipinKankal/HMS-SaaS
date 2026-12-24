package com.hms.modules.radiology.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyProcedure;
import com.hms.modules.radiology.mapper.RadiologyOrderMapper;
import com.hms.modules.radiology.policy.RadiologyOrderStatusTransitionPolicy;
import com.hms.modules.radiology.repository.RadiologyOrderRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.modules.patientbilling.service.PatientCancellationAdjustmentService;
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
    private final DoctorProfileRepository doctorProfileRepository;
    private final AuditService auditService;
    private final RadiologyBillingService billingService;
    private final PatientCancellationAdjustmentService cancellationAdjustments;

    public RadiologyOrderService(RadiologyOrderRepository repository,
                                 RadiologyProcedureRepository procedureRepository,
                                 RadiologyOrderStatusTransitionPolicy transitionPolicy,
                                 NumberingService numberingService,
                                 AuthorizationService authorizationService,
                                 DoctorProfileRepository doctorProfileRepository,
                                 AuditService auditService,
                                 RadiologyBillingService billingService,
                                 PatientCancellationAdjustmentService cancellationAdjustments) {
        this.repository = repository;
        this.procedureRepository = procedureRepository;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.doctorProfileRepository = doctorProfileRepository;
        this.auditService = auditService;
        this.billingService = billingService;
        this.cancellationAdjustments = cancellationAdjustments;
    }

    @Transactional(readOnly = true)
    public PageResponse<RadiologyOrderResponse> list(UUID patientId, UUID procedureId, String status,
                                                     int page, int size) {
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RadiologyOrder> results = repository.search(patientId, procedureId, status, branchId, pageRequest);
        return PageResponse.from(results, this::toResponse);
    }

    @Transactional(readOnly = true)
    public RadiologyOrderResponse get(UUID id) {
        return toResponse(requireOrder(id));
    }

    @Transactional
    public RadiologyOrderResponse create(RadiologyOrderRequest request) {
        authorizationService.requireAnyPermission(PERMISSION_ORDER_CREATE, "PATIENT_BILL_CREATE");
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
        billingService.validateOrderRequest(
                request.patientId(), request.opdVisitId(), request.admissionId(), procedure.getId());

        RadiologyOrder entity = new RadiologyOrder();
        RadiologyOrderMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setStatus(STATUS_ORDERED);
        entity.setOrderedBy(resolveOrderingDoctorId(request.orderedBy(), organizationId, branchId));
        entity.setAccessionNumber(numberingService.next(SEQUENCE_TYPE, organizationId, branchId, ACCESSION_PREFIX));
        Instant now = Instant.now();
        entity.setOrderedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyOrder saved = repository.save(entity);
        repository.flush();
        var bill = billingService.billOrderAfterCreation(saved.getId());
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_ORDER_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return RadiologyOrderMapper.toResponse(
                saved, billingService.billingStatus(saved.getId()), bill == null ? null : bill.id());
    }

    private UUID resolveOrderingDoctorId(UUID requestedDoctorId, UUID organizationId, UUID branchId) {
        UUID candidate = requestedDoctorId != null ? requestedDoctorId : authorizationService.currentUserId();
        if (candidate == null) return null;

        UUID doctorId = doctorProfileRepository.findBookingOptions(organizationId, branchId, null).stream()
                .filter(java.util.Objects::nonNull)
                .filter(option -> option.doctorId().equals(candidate) || option.userId().equals(candidate))
                .map(option -> option.doctorId())
                .findFirst()
                .orElse(null);
        if (doctorId != null) return doctorId;
        if (requestedDoctorId != null) {
            throw new BusinessValidationException("RADIOLOGY_ORDER_DOCTOR_UNAVAILABLE",
                    "Ordering doctor must be active in the current branch");
        }
        return null;
    }

    @Transactional
    public RadiologyOrderResponse advanceStatus(UUID id, String requestedStatus) {
        if ("CANCELLED".equals(requestedStatus)) {
            throw new BusinessValidationException(
                    "RADIOLOGY_CANCELLATION_REASON_REQUIRED", "Use the cancellation endpoint and provide a reason");
        }
        RadiologyOrder entity = requireOrder(id);
        transitionPolicy.validate(entity.getStatus(), requestedStatus);
        entity.setStatus(requestedStatus);
        entity.setUpdatedAt(Instant.now());
        RadiologyOrder saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_ORDER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toResponse(saved);
    }

    @Transactional
    public RadiologyOrderResponse cancel(UUID id, String reason) {
        authorizationService.requirePermission(PERMISSION_ORDER_CREATE);
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BusinessValidationException(
                    "RADIOLOGY_CANCELLATION_REASON_REQUIRED",
                    "Cancellation reason is required (maximum 500 characters)");
        }
        RadiologyOrder order = repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology order not found"));
        requireScope(order);
        if ("CANCELLED".equals(order.getStatus())) {
            return toResponse(order);
        }
        if (billingService.hasCompletedStudy(id)) {
            throw new com.hms.common.exception.ConflictException(
                    "RADIOLOGY_ORDER_PERFORMED", "Completed radiology studies cannot be cancelled");
        }
        transitionPolicy.validate(order.getStatus(), "CANCELLED");
        String oldStatus = order.getStatus();
        cancellationAdjustments.creditCancelledClinicalCharges(
                "RADIOLOGY", order.getId(), order.getOrganizationId(), order.getBranchId(), order.getPatientId(),
                billingService.chargeIdForOrder(id), reason);
        order.setStatus("CANCELLED");
        order.setUpdatedAt(Instant.now());
        RadiologyOrder saved = repository.save(order);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_ORDER_CANCEL", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId())
                .withOrganization(saved.getOrganizationId())
                .withBranch(saved.getBranchId())
                .withSnapshot(Map.of("status", oldStatus), Map.of(
                        "status", "CANCELLED", "reason", reason,
                        "performedBy", authorizationService.currentUserId())));
        return toResponse(saved);
    }

    @Transactional
    public RadiologyOrder requireOrder(UUID id) {
        RadiologyOrder order = require(id);
        requireScope(order);
        return order;
    }

    private void requireScope(RadiologyOrder order) {
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        if (branchId != null && !branchId.equals(order.getBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology order not found");
        }
    }

    private RadiologyOrder require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology order not found"));
    }

    private RadiologyOrderResponse toResponse(RadiologyOrder order) {
        return RadiologyOrderMapper.toResponse(
                order, billingService.billingStatus(order.getId()), billingService.billIdForOrder(order.getId()));
    }
}