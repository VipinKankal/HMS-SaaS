package com.hms.modules.laboratory.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabResultRequest;
import com.hms.modules.laboratory.dto.request.LabResultValueRequest;
import com.hms.modules.laboratory.dto.response.LabResultResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabResult;
import com.hms.modules.laboratory.entity.LabResultValue;
import com.hms.modules.laboratory.policy.LabResultTransitionPolicy;
import com.hms.modules.laboratory.mapper.LabResultMapper;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabResultRepository;
import com.hms.modules.laboratory.repository.LabResultValueRepository;
@Service
public class LabResultService {

    private static final String ITEM_NOT_FOUND_CODE = "LAB_ORDER_ITEM_NOT_FOUND";
    private static final String RESULT_NOT_FOUND_CODE = "LAB_RESULT_NOT_FOUND";
    private static final String RESULT_FINALIZED_CODE = "LAB_RESULT_FINALIZED";
    private static final String RESULT_ENTERED_STATUS = "RESULT_ENTERED";
    private static final String VERIFIED_STATUS = "VERIFIED";
    private static final String FINALIZED_STATUS = "FINALIZED";
    private static final String AMENDED_STATUS = "AMENDED";
    private static final String ITEM_COMPLETED_STATUS = "COMPLETED";

    private static final String PERMISSION_ENTER = "LAB_RESULT_ENTER";
    private static final String PERMISSION_VERIFY = "LAB_RESULT_VERIFY";
    private static final String PERMISSION_FINALIZE = "LAB_RESULT_FINALIZE";
    private static final String PERMISSION_AMEND = "LAB_RESULT_AMEND";

    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabResult";

    private final LabResultRepository resultRepository;
    private final LabResultValueRepository valueRepository;
    private final LabOrderItemRepository itemRepository;
    private final LabOrderService orderService;
    private final LabResultTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public LabResultService(LabResultRepository resultRepository,
                            LabResultValueRepository valueRepository,
                            LabOrderItemRepository itemRepository,
                            LabOrderService orderService,
                            LabResultTransitionPolicy transitionPolicy,
                            AuthorizationService authorizationService,
                            AuditService auditService) {
        this.resultRepository = resultRepository;
        this.valueRepository = valueRepository;
        this.itemRepository = itemRepository;
        this.orderService = orderService;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public LabResultResponse getByOrderItem(UUID labOrderItemId) {
        orderService.requireResultViewPermission();
        LabOrderItem item = requireItem(labOrderItemId);
        LabOrder order = orderService.requireResultViewOrder(item.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        UUID currentBranch = authorizationService.currentUser().branch().orElse(null);
        if (currentBranch != null && !currentBranch.equals(order.getBranchId())) {
            throw new ResourceNotFoundException(ITEM_NOT_FOUND_CODE, "Lab order not in current user's branch");
        }
        return toResponse(requireResultForItem(labOrderItemId));
    }

    @Transactional(readOnly = true)
    public List<LabResultResponse> listByOrder(UUID labOrderId) {
        com.hms.modules.laboratory.entity.LabOrder order = orderService.requireResultViewOrder(labOrderId);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        List<LabOrderItem> items = itemRepository.findByLabOrderId(labOrderId);
        List<UUID> itemIds = items.stream().map(value -> value.getId()).toList();
        if (itemIds.isEmpty()) {
            return List.of();
        }
        List<LabResult> results = resultRepository.findByLabOrderItemIdIn(itemIds);
        return results.stream().map(this::toResponse).toList();
    }

    @Transactional
    public LabResultResponse enter(UUID labOrderItemId, LabResultRequest request) {
        authorizationService.requirePermission(PERMISSION_ENTER);
        LabOrderItem item = requireItem(labOrderItemId);
        LabOrder order = orderService.requireOrder(item.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());

        LabResult entity = resultRepository
                .findFirstByLabOrderItemIdOrderByCreatedAtDesc(labOrderItemId)
                .orElseGet(() -> {
                    LabResult created = new LabResult();
                    created.setLabOrderItemId(labOrderItemId);
                    created.setCreatedAt(Instant.now());
                    return created;
                });
        if (FINALIZED_STATUS.equals(entity.getStatus())) {
            throw new ConflictException(RESULT_FINALIZED_CODE,
                    "Finalized results must be amended before new values can be entered");
        }
        Instant now = Instant.now();
        entity.setStatus(RESULT_ENTERED_STATUS);
        entity.setResultSummary(request.resultSummary());
        entity.setEnteredBy(authorizationService.currentUserId());
        entity.setEnteredAt(now);
        entity.setUpdatedAt(now);
        LabResult saved = resultRepository.save(entity);

        if (entity.getId() != null) {
            valueRepository.deleteAll(valueRepository.findByLabResultId(entity.getId()));
        }
        List<LabResultValue> values = buildValues(saved, request, now);
        if (!values.isEmpty()) {
            valueRepository.saveAll(values);
        }
        orderService.advanceWorkflowStage(order, "RESULT_ENTERED");
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_RESULT_ENTERED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return toResponse(saved);
    }

    @Transactional
    public LabResultResponse update(UUID resultId, LabResultRequest request) {
        authorizationService.requirePermission(PERMISSION_ENTER);
        LabResult entity = requireResult(resultId);
        requireOrganizationForResult(entity);
        return enter(entity.getLabOrderItemId(), request);
    }

    @Transactional
    public LabResultResponse verify(UUID resultId) {
        authorizationService.requirePermission(PERMISSION_VERIFY);
        LabResult entity = requireResult(resultId);
        LabOrder order = requireOrganizationForResult(entity);
        transitionPolicy.validate(entity.getStatus(), VERIFIED_STATUS);
        entity.setStatus(VERIFIED_STATUS);
        entity.setVerifiedBy(authorizationService.currentUserId());
        entity.setVerifiedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        LabResult saved = resultRepository.save(entity);
        if (allResultsVerified(order.getId())) {
            orderService.advanceWorkflowStage(order, VERIFIED_STATUS);
        }
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_RESULT_VERIFIED", AUDIT_ENTITY_TYPE, saved.getId()));
        return toResponse(saved);
    }

    @Transactional
    public LabResultResponse finalize(UUID resultId) {
        authorizationService.requirePermission(PERMISSION_FINALIZE);
        LabResult entity = requireResult(resultId);
        LabOrder order = requireOrganizationForResult(entity);
        transitionPolicy.validate(entity.getStatus(), FINALIZED_STATUS);
        entity.setStatus(FINALIZED_STATUS);
        entity.setFinalizedBy(authorizationService.currentUserId());
        entity.setFinalizedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        LabResult saved = resultRepository.save(entity);

        LabOrderItem item = requireItem(saved.getLabOrderItemId());
        item.setStatus(ITEM_COMPLETED_STATUS);
        item.setUpdatedAt(Instant.now());
        itemRepository.save(item);
        if (allItemsFinalized(order.getId())) {
            orderService.advanceWorkflowStage(order, FINALIZED_STATUS);
        }

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_RESULT_FINALIZED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return toResponse(saved);
    }

    @Transactional
    public LabResultResponse amend(UUID resultId) {
        authorizationService.requirePermission(PERMISSION_AMEND);
        LabResult entity = requireResult(resultId);
        LabOrder order = requireOrganizationForResult(entity);
        transitionPolicy.validate(entity.getStatus(), AMENDED_STATUS);
        entity.setStatus(AMENDED_STATUS);
        entity.setAmendedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        LabResult saved = resultRepository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_RESULT_AMENDED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return toResponse(saved);
    }

    private List<LabResultValue> buildValues(LabResult result, LabResultRequest request, Instant now) {
        List<LabResultValue> values = new ArrayList<>();
        if (request.values() == null) {
            return values;
        }
        int index = 0;
        for (LabResultValueRequest valueRequest : request.values()) {
            LabResultValue value = new LabResultValue();
            value.setLabResultId(result.getId());
            value.setParameterName(valueRequest.parameterName());
            value.setValueText(valueRequest.resultValue());
            value.setUnit(valueRequest.unit());
            value.setReferenceRange(valueRequest.referenceRange());
            value.setAbnormalFlag(valueRequest.flag());
            value.setSequenceNumber(index++);
            value.setCreatedAt(now);
            value.setUpdatedAt(now);
            values.add(value);
        }
        return values;
    }

    private LabOrder requireOrganizationForResult(LabResult result) {
        LabOrderItem item = requireItem(result.getLabOrderItemId());
        return orderService.requireOrder(item.getLabOrderId());
    }

    private boolean allResultsVerified(UUID labOrderId) {
        List<LabOrderItem> items = itemRepository.findByLabOrderId(labOrderId).stream()
                .filter(item -> !"CANCELLED".equals(item.getStatus()))
                .toList();
        return !items.isEmpty() && items.stream().allMatch(item -> resultRepository
                .findFirstByLabOrderItemIdOrderByCreatedAtDesc(item.getId())
                .map(result -> Set.of(VERIFIED_STATUS, FINALIZED_STATUS, AMENDED_STATUS).contains(result.getStatus()))
                .orElse(false));
    }

    private boolean allItemsFinalized(UUID labOrderId) {
        List<LabOrderItem> items = itemRepository.findByLabOrderId(labOrderId);
        List<LabOrderItem> activeItems = items.stream()
                .filter(item -> !"CANCELLED".equals(item.getStatus()))
                .toList();
        return !activeItems.isEmpty()
                && activeItems.stream().allMatch(item -> ITEM_COMPLETED_STATUS.equals(item.getStatus()));
    }

    private LabOrderItem requireItem(UUID id) {
        return itemRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(ITEM_NOT_FOUND_CODE, "Lab order item not found"));
    }

    private LabResult requireResult(UUID id) {
        return resultRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(RESULT_NOT_FOUND_CODE, "Lab result not found"));
    }

    private LabResult requireResultForItem(UUID labOrderItemId) {
        return resultRepository.findFirstByLabOrderItemIdOrderByCreatedAtDesc(labOrderItemId)
                .orElseThrow(() -> new ResourceNotFoundException(RESULT_NOT_FOUND_CODE,
                        "No lab result has been entered for this order item"));
    }

    private LabResultResponse toResponse(LabResult entity) {
        return LabResultMapper.toResponse(entity, valueRepository.findByLabResultId(entity.getId()));
    }
}