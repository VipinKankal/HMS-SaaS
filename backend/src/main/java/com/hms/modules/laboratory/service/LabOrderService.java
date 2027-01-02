package com.hms.modules.laboratory.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabOrderItemRequest;
import com.hms.modules.laboratory.dto.request.LabOrderRequest;
import com.hms.modules.laboratory.dto.response.LabOrderResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabTestMaster;
import com.hms.modules.laboratory.policy.LabOrderStatusTransitionPolicy;
import com.hms.modules.laboratory.mapper.LabOrderMapper;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.patientbilling.service.PatientCancellationAdjustmentService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.pricing.service.LaboratoryPricing;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.service.DoctorPortalService;

@Service
public class LabOrderService {

    private static final String NOT_FOUND_CODE = "LAB_ORDER_NOT_FOUND";
    private static final String ITEMS_REQUIRED_CODE = "LAB_ORDER_ITEMS_REQUIRED";
    private static final String TEST_MASTER_NOT_FOUND_CODE = "LAB_TEST_MASTER_NOT_FOUND";
    private static final String TEST_MASTER_ORGANIZATION_MISMATCH_CODE = "LAB_TEST_MASTER_ORGANIZATION_MISMATCH";
    private static final String FINALIZED_ORDER_CODE = "LAB_ORDER_FINALIZED";
    private static final String SEQUENCE_TYPE = "LAB_ORDER";
    private static final String NUMBER_PREFIX = "LAB-";
    private static final String DEFAULT_STATUS = "ORDERED";
    private static final String DEFAULT_ITEM_STATUS = "PENDING";
    private static final Map<String, Integer> WORKFLOW_STAGE_RANKS = Map.of(
            "BOOKED", 0,
            "SAMPLE_COLLECTED", 1,
            "RESULT_ENTERED", 2,
            "VERIFIED", 3,
            "FINALIZED", 4);
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabOrder";

    private final LabOrderRepository repository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final LabOrderItemRepository itemRepository;
    private final LabTestMasterRepository testMasterRepository;
    private final NumberingService numberingService;
    private final LabOrderStatusTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LaboratoryPricing laboratoryPricing;
    private final LabOrderBillingService billingService;
    private final PatientCancellationAdjustmentService cancellationAdjustments;
    private final DoctorPortalService doctorPortalService;

    public LabOrderService(LabOrderRepository repository,
            DoctorProfileRepository doctorProfileRepository,
            LabOrderItemRepository itemRepository,
            LabTestMasterRepository testMasterRepository,
            NumberingService numberingService,
            LabOrderStatusTransitionPolicy transitionPolicy,
            AuthorizationService authorizationService,
            AuditService auditService,
            LaboratoryPricing laboratoryPricing,
            LabOrderBillingService billingService,
            PatientCancellationAdjustmentService cancellationAdjustments,
            DoctorPortalService doctorPortalService) {
        this.repository = repository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.itemRepository = itemRepository;
        this.testMasterRepository = testMasterRepository;
        this.numberingService = numberingService;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.laboratoryPricing = laboratoryPricing;
        this.billingService = billingService;
        this.cancellationAdjustments = cancellationAdjustments;
        this.doctorPortalService = doctorPortalService;
    }

    public void requireResultViewPermission() {
        if (authorizationService.hasPermission("LAB_RESULT_VIEW")) {
            return;
        }
        authorizationService.requireRole("DOCTOR");
        authorizationService.requirePermission("DOCTOR_CLINICAL_RECORD_VIEW");
    }

    @Transactional(readOnly = true)
    public LabOrder requireResultViewOrder(UUID id) {
        requireResultViewPermission();
        LabOrder order = requireOrder(id);
        if (!authorizationService.hasPermission("LAB_RESULT_VIEW")) {
            doctorPortalService.recordDiagnosticView(
                    order.getPatientId(), null, order.getId(), "PATHOLOGY");
        }
        return order;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabOrderResponse> list(UUID patientId, String status, int page, int size) {
        authorizationService.requireAnyPermission("LAB_ORDER_VIEW", "LAB_RESULT_VIEW");
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "orderedAt"));
        Page<LabOrder> results = repository.search(patientId, status, branchId, pageRequest);
        return PageResponse.from(results, this::toResponse);
    }

    @Transactional(readOnly = true)
    public LabOrderResponse get(UUID id) {
        authorizationService.requireAnyPermission("LAB_ORDER_VIEW", "LAB_RESULT_VIEW");
        return toResponse(requireOrder(id));
    }

    @Transactional
    public LabOrderResponse create(LabOrderRequest request) {
        authorizationService.requireAnyPermission("LAB_ORDER_CREATE", "PATIENT_BILL_CREATE");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (request.items() == null || request.items().isEmpty()) {
            throw new BusinessValidationException(ITEMS_REQUIRED_CODE,
                    "At least one lab order item is required");
        }
        billingService.validateOrderAssociation(request.patientId(), request.opdVisitId(), request.admissionId());
        LabOrder entity = new LabOrder();
        entity.setId(UUID.randomUUID());
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.patientId());
        entity.setOpdVisitId(request.opdVisitId());
        entity.setAdmissionId(request.admissionId());
        DoctorBookingOptionResponse orderingDoctor =
                resolveOrderingDoctor(request.orderedBy(), organizationId, branchId);
        entity.setOrderedBy(orderingDoctor == null ? null : orderingDoctor.doctorId());
        entity.setOrderedByDoctorName(doctorDisplayName(orderingDoctor));
        entity.setPriority(request.priority());
        entity.setClinicalNotes(request.clinicalNotes());
        entity.setDisplayedBookingAt(request.displayedBookingAt());
        Instant now = Instant.now();
        entity.setStatus(DEFAULT_STATUS);
        entity.setWorkflowStage("BOOKED");
        entity.setOrderedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        List<LabOrderItem> items = new ArrayList<>();
        for (LabOrderItemRequest itemRequest : request.items()) {
            items.add(buildItem(entity, itemRequest, request.priority(), now));
        }
        entity.setOrderNumber(numberingService.next(SEQUENCE_TYPE, organizationId, branchId, NUMBER_PREFIX));
        LabOrder saved = repository.save(entity);
        itemRepository.saveAll(items);
        repository.flush();
        itemRepository.flush();
        var bill = billingService.billOrderAfterCreation(saved.getId());
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_ORDER_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(request.patientId()));
        return toResponse(saved, bill == null ? null : bill.id());
    }

    private DoctorBookingOptionResponse resolveOrderingDoctor(
            UUID requestedDoctorId, UUID organizationId, UUID branchId) {
        UUID candidate = requestedDoctorId != null ? requestedDoctorId : authorizationService.currentUserId();
        if (candidate == null)
            return null;

        var eligibleDoctors = doctorProfileRepository.findBookingOptions(organizationId, branchId, null);
        DoctorBookingOptionResponse doctor = eligibleDoctors.stream()
                .filter(option -> option != null && option.doctorId() != null
                        && option.doctorId().equals(candidate))
                .findFirst()
                .orElseGet(() -> eligibleDoctors.stream()
                        .filter(option -> option != null && option.userId() != null
                                && option.userId().equals(candidate))
                        .findFirst()
                        .orElse(null));
        if (doctor != null) return doctor;
        if (requestedDoctorId != null) {
            throw new BusinessValidationException("LAB_ORDER_DOCTOR_UNAVAILABLE",
                    "Ordering doctor must be active in the current branch");
        }
        return null;
    }

    private static String doctorDisplayName(DoctorBookingOptionResponse doctor) {
        if (doctor == null) return null;
        String name = java.util.stream.Stream.of(
                doctor.firstName(), doctor.middleName(), doctor.lastName())
                .filter(value -> value != null && !value.isBlank())
                .collect(java.util.stream.Collectors.joining(" "));
        return name.isBlank() ? null : "Dr. " + name;
    }

    public void advanceWorkflowStage(LabOrder order, String workflowStage) {
        if (order == null || "CANCELLED".equals(order.getWorkflowStage())
                || "CANCELLED".equals(order.getStatus())) {
            return;
        }
        requireScope(order);
        int currentRank = WORKFLOW_STAGE_RANKS.getOrDefault(
                workflowStageFor(order), WORKFLOW_STAGE_RANKS.get("BOOKED"));
        int requestedRank = WORKFLOW_STAGE_RANKS.getOrDefault(workflowStage, -1);
        if (requestedRank > currentRank) {
            order.setWorkflowStage(workflowStage);
            order.setUpdatedAt(Instant.now());
            repository.save(order);
        }
    }

    private static String workflowStageFor(LabOrder order) {
        if ("CANCELLED".equals(order.getStatus())) return "CANCELLED";
        if ("REPORTED".equals(order.getStatus())) return "FINALIZED";
        return order.getWorkflowStage() == null ? "BOOKED" : order.getWorkflowStage();
    }

    @Transactional
    public LabOrderResponse updateStatus(UUID id, String requestedStatus) {
        if ("CANCELLED".equals(requestedStatus)) {
            throw new BusinessValidationException(
                    "LAB_CANCELLATION_REASON_REQUIRED", "Use the cancellation endpoint and provide a reason");
        }
        LabOrder entity = requireOrder(id);
        if ("REPORTED".equals(entity.getStatus())) {
            throw new ConflictException(FINALIZED_ORDER_CODE, "A reported lab order cannot be changed");
        }
        transitionPolicy.validate(entity.getStatus(), requestedStatus);
        entity.setStatus(requestedStatus);
        if ("CANCELLED".equals(requestedStatus)) {
            entity.setWorkflowStage("CANCELLED");
        }
        entity.setUpdatedAt(Instant.now());
        LabOrder saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_ORDER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toResponse(saved);
    }

    @Transactional
    public void markReported(UUID id) {
        LabOrder entity = requireOrder(id);
        if ("REPORTED".equals(entity.getStatus()) || "CANCELLED".equals(entity.getStatus())) {
            return;
        }
        transitionPolicy.validate(entity.getStatus(), "REPORTED");
        entity.setStatus("REPORTED");
        entity.setWorkflowStage("FINALIZED");
        entity.setUpdatedAt(Instant.now());
        LabOrder saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_ORDER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
    }

    @Transactional
    public LabOrderResponse cancel(UUID id, String reason) {
        authorizationService.requirePermission("LAB_ORDER_CREATE");
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BusinessValidationException(
                    "LAB_CANCELLATION_REASON_REQUIRED", "Cancellation reason is required (maximum 500 characters)");
        }
        LabOrder order = repository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Lab order not found"));
        requireScope(order);
        if ("CANCELLED".equals(order.getStatus())) {
            return toResponse(order);
        }
        List<LabOrderItem> items = itemRepository.findByLabOrderId(id);
        if (items.stream()
                .anyMatch(item -> "COMPLETED".equals(item.getStatus()) || "REPORTED".equals(item.getStatus()))) {
            throw new ConflictException(
                    "LAB_ORDER_PERFORMED", "Reported or completed laboratory work cannot be cancelled");
        }
        if (billingService.hasCollectedSample(id)) {
            throw new ConflictException(
                    "LAB_ORDER_SAMPLE_COLLECTED", "An order with a collected or received sample cannot be cancelled");
        }
        String oldStatus = order.getStatus();
        transitionPolicy.validate(order.getStatus(), "CANCELLED");
        cancellationAdjustments.creditCancelledClinicalCharges(
                "LAB", order.getId(), order.getOrganizationId(), order.getBranchId(), order.getPatientId(),
                chargesFor(items), reason);
        items.forEach(item -> {
            item.setStatus("CANCELLED");
            item.setUpdatedAt(Instant.now());
        });
        itemRepository.saveAll(items);
        order.setStatus("CANCELLED");
        order.setWorkflowStage("CANCELLED");
        order.setUpdatedAt(Instant.now());
        LabOrder saved = repository.save(order);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_ORDER_CANCEL", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId())
                .withOrganization(saved.getOrganizationId())
                .withBranch(saved.getBranchId())
                .withSnapshot(Map.of("status", oldStatus), Map.of(
                        "status", "CANCELLED", "reason", reason,
                        "performedBy", authorizationService.currentUserId())));
        return toResponse(saved);
    }

    private List<UUID> chargesFor(List<LabOrderItem> items) {
        return items.stream()
                .map(item -> billingService.chargeIdForItem(item.getId()))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private LabOrderItem buildItem(LabOrder order, LabOrderItemRequest itemRequest,
            String orderPriority, Instant now) {
        LabTestMaster test = testMasterRepository.findForUpdate(itemRequest.labTestMasterId())
                .orElseThrow(() -> new ResourceNotFoundException(TEST_MASTER_NOT_FOUND_CODE,
                        "Lab test master not found"));
        if (!order.getOrganizationId().equals(test.getOrganizationId())) {
            throw new ConflictException(TEST_MASTER_ORGANIZATION_MISMATCH_CODE,
                    "Lab test master belongs to a different organization");
        }
        LabOrderItem item = new LabOrderItem();
        item.setLabOrderId(order.getId());
        item.setLabTestMasterId(test.getId());
        item.setTestCodeSnapshot(test.getCode());
        item.setTestNameSnapshot(test.getName());
        if (!"ACTIVE".equals(test.getStatus()) || test.getDeletedAt() != null)
            throw new BusinessValidationException(
                    "LAB_TEST_INACTIVE", "Inactive laboratory tests cannot be ordered");
        var effective = laboratoryPricing.resolve(order.getOrganizationId(), test.getId(), order.getBranchId(), now);
        if (effective == null) {
            throw new BusinessValidationException(
                    "LAB_PRICING_PENDING", "No effective laboratory price is available for this test");
        }
        item.setPriceSnapshot(effective.rate());
        item.setPricingVersionId(effective.versionId());
        item.setPriority(itemRequest.priority() != null ? itemRequest.priority() : orderPriority);
        item.setStatus(DEFAULT_ITEM_STATUS);
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        return item;
    }

    private LabOrderResponse toResponse(LabOrder entity) {
        return toResponse(entity, authorizationService.hasRole("DOCTOR")
                ? null : billingService.billIdForOrder(entity.getId()));
    }

    private LabOrderResponse toResponse(LabOrder entity, UUID patientBillId) {
        List<LabOrderItem> items = itemRepository.findByLabOrderId(entity.getId());
        boolean doctor = authorizationService.hasRole("DOCTOR");
        String billingStatus = null;
        if (!doctor && "CANCELLED".equals(entity.getStatus())) {
            billingStatus = "CANCELLED";
        } else if (!doctor) {
            List<String> billingStatuses = items.stream().map(billingService::billingStatus).toList();
            billingStatus = billingStatuses.isEmpty() ? "PENDING_BILLING"
                    : billingStatuses.contains("PENDING_PRICING") ? "PENDING_PRICING"
                            : billingStatuses.stream().allMatch("BILLED"::equals) ? "BILLED"
                                    : billingStatuses.stream().anyMatch("BILLED"::equals) ? "PARTIALLY_BILLED"
                                            : "PENDING_BILLING";
        }
        return LabOrderMapper.toResponse(
                entity, items, billingStatus, patientBillId, !doctor, !doctor,
                workflowStageFor(entity), entity.getOrderNumber(), entity.getOrderedByDoctorName());
    }

    public LabOrder requireOrder(UUID id) {
        LabOrder order = require(id);
        requireScope(order);
        return order;
    }

    public LabOrder requireOrder(UUID id, UUID organizationId) {
        LabOrder order = require(id);
        authorizationService.requireOrganizationMatch(organizationId);
        requireScope(order);
        return order;
    }

    private void requireScope(LabOrder order) {
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        if (branchId != null && !branchId.equals(order.getBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Lab order not found");
        }
    }

    private LabOrder require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Lab order not found"));
    }
}
