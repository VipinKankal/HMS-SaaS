package com.hms.modules.laboratory.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
import com.hms.modules.opd.service.NumberingService;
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
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabOrder";

    private final LabOrderRepository repository;
    private final LabOrderItemRepository itemRepository;
    private final LabTestMasterRepository testMasterRepository;
    private final NumberingService numberingService;
    private final LabOrderStatusTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.hms.modules.pricing.service.LaboratoryPricing laboratoryPricing;

    public LabOrderService(LabOrderRepository repository,
                           LabOrderItemRepository itemRepository,
                           LabTestMasterRepository testMasterRepository,
                           NumberingService numberingService,
                           LabOrderStatusTransitionPolicy transitionPolicy,
                           AuthorizationService authorizationService,
                           AuditService auditService) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.testMasterRepository = testMasterRepository;
        this.numberingService = numberingService;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabOrderResponse> list(UUID patientId, String status, int page, int size) {
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(LabOrder::getOrderedAt)));
        Page<LabOrder> results = repository.search(patientId, status, branchId, pageRequest);
        return PageResponse.from(results, this::toResponse);
    }

    @Transactional(readOnly = true)
    public LabOrderResponse get(UUID id) {
        LabOrder order = require(id);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        if (branchId != null && !branchId.equals(order.getBranchId())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Lab order not found");
        }
        return toResponse(order);
    }

    @Transactional
    public LabOrderResponse create(LabOrderRequest request) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        if (request.items() == null || request.items().isEmpty()) {
            throw new BusinessValidationException(ITEMS_REQUIRED_CODE,
                    "At least one lab order item is required");
        }
        LabOrder entity = new LabOrder();
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setPatientId(request.patientId());
        entity.setOpdVisitId(request.opdVisitId());
        entity.setAdmissionId(request.admissionId());
        entity.setOrderedBy(request.orderedBy() != null ? request.orderedBy() : authorizationService.currentUserId());
        entity.setPriority(request.priority());
        entity.setClinicalNotes(request.clinicalNotes());
        entity.setOrderNumber(numberingService.next(SEQUENCE_TYPE, organizationId, branchId, NUMBER_PREFIX));
        Instant now = Instant.now();
        entity.setStatus(DEFAULT_STATUS);
        entity.setOrderedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        LabOrder saved = repository.save(entity);

        List<LabOrderItem> items = new ArrayList<>();
        for (LabOrderItemRequest itemRequest : request.items()) {
            items.add(buildItem(saved, itemRequest, request.priority(), now));
        }
        itemRepository.saveAll(items);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_ORDER_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(request.patientId()));
        return toResponse(saved);
    }

    @Transactional
    public LabOrderResponse updateStatus(UUID id, String requestedStatus) {
        LabOrder entity = require(id);
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if ("REPORTED".equals(entity.getStatus())) {
            throw new ConflictException(FINALIZED_ORDER_CODE, "A reported lab order cannot be changed");
        }
        transitionPolicy.validate(entity.getStatus(), requestedStatus);
        entity.setStatus(requestedStatus);
        entity.setUpdatedAt(Instant.now());
        LabOrder saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_ORDER_STATUS_CHANGE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId()));
        return toResponse(saved);
    }

    private LabOrderItem buildItem(LabOrder order, LabOrderItemRequest itemRequest,
                                   String orderPriority, Instant now) {
        LabTestMaster test = testMasterRepository.findById(itemRequest.labTestMasterId())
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
        if (!"ACTIVE".equals(test.getStatus())) throw new BusinessValidationException(
                "LAB_TEST_INACTIVE", "Inactive laboratory tests cannot be ordered");
        var effective = laboratoryPricing.resolve(order.getOrganizationId(), test.getId(), order.getBranchId(), now);
        // Ordering remains a clinical action. Missing pricing is explicit and billing must reject it.
        item.setPriceSnapshot(effective == null ? null : effective.rate());
        item.setPricingVersionId(effective == null ? null : effective.versionId());
        item.setPriority(itemRequest.priority() != null ? itemRequest.priority() : orderPriority);
        item.setStatus(DEFAULT_ITEM_STATUS);
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        return item;
    }

    private LabOrderResponse toResponse(LabOrder entity) {
        List<LabOrderItem> items = itemRepository.findByLabOrderId(entity.getId());
        return LabOrderMapper.toResponse(entity, items);
    }

    public LabOrder requireOrder(UUID id) {
        return require(id);
    }

    public LabOrder requireOrder(UUID id, UUID organizationId) {
        LabOrder order = require(id);
        authorizationService.requireOrganizationMatch(organizationId);
        return order;
    }

    private LabOrder require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Lab order not found"));
    }
}
