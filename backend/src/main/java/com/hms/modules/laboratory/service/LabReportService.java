package com.hms.modules.laboratory.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.document.service.DocumentService;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.response.LabReportResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabReport;
import com.hms.modules.laboratory.mapper.LabReportMapper;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.laboratory.repository.LabReportRepository;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.document.dto.response.DocumentDownloadResponse;
@Service
public class LabReportService {

    private static final String REPORT_NOT_FOUND_CODE = "LAB_REPORT_NOT_FOUND";
    private static final String NO_ITEMS_CODE = "LAB_REPORT_NO_ITEMS";
    private static final String INCOMPLETE_CODE = "LAB_REPORT_INCOMPLETE";
    private static final String FINALIZED_CODE = "LAB_REPORT_FINALIZED";
    private static final String SEQUENCE_TYPE = "LAB_REPORT";
    private static final String NUMBER_PREFIX = "RPT-";
    private static final String FINALIZED_STATUS = "FINALIZED";
    private static final String AMENDED_STATUS = "AMENDED";
    private static final String AUDIT_MODULE = "LABORATORY";
    private static final String AUDIT_ENTITY_TYPE = "LabReport";

    private final LabReportRepository repository;
    private final LabOrderItemRepository itemRepository;
    private final LabOrderService orderService;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LabReportPdfService pdfService;
    private final DocumentService documentService;

    public LabReportService(LabReportRepository repository,
                            LabOrderRepository orderRepository,
                            LabOrderItemRepository itemRepository,
                            LabOrderService orderService,
                            NumberingService numberingService,
                            AuthorizationService authorizationService,
                            AuditService auditService,
                            LabReportPdfService pdfService,
                            DocumentService documentService) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.orderService = orderService;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.pdfService = pdfService;
        this.documentService = documentService;
    }

    @Transactional(readOnly = true)
    public LabReportResponse getByOrder(UUID labOrderId) {
        LabOrder order = orderService.requireResultViewOrder(labOrderId);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        return LabReportMapper.toResponse(repository
                .findFirstByLabOrderIdOrderByCreatedAtDesc(labOrderId)
                .orElseThrow(() -> new ResourceNotFoundException(REPORT_NOT_FOUND_CODE,
                        "No lab report has been generated for this order")), order.getOrderedByDoctorName());
    }

    @Transactional(readOnly = true)
    public DocumentDownloadResponse issuePrintDownload(UUID labOrderId) {
        authorizationService.requirePermission("LAB_REPORT_PRINT");
        LabOrder order = orderService.requireOrder(labOrderId);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        LabReport report = repository.findFirstByLabOrderIdOrderByCreatedAtDesc(labOrderId)
                .filter(value -> FINALIZED_STATUS.equals(value.getStatus())
                        || AMENDED_STATUS.equals(value.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException(REPORT_NOT_FOUND_CODE,
                        "A finalized report is not available for this order"));
        if (report.getDocumentId() == null) {
            throw new ResourceNotFoundException(REPORT_NOT_FOUND_CODE,
                    "The finalized report document is not available");
        }
        return documentService.issueDownload(report.getDocumentId());
    }

    @Transactional
    public LabReportResponse generate(UUID labOrderId) {
        authorizationService.requirePermission("LAB_RESULT_FINALIZE");
        LabOrder order = orderService.requireOrder(labOrderId);
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        List<LabOrderItem> items = itemRepository.findByLabOrderId(labOrderId);
        if (items.isEmpty()) {
            throw new ConflictException(NO_ITEMS_CODE, "No tests exist on this lab order");
        }
        boolean allFinalized = items.stream()
                .allMatch(item -> "COMPLETED".equals(item.getStatus()) || "CANCELLED".equals(item.getStatus()))
                && items.stream().anyMatch(item -> "COMPLETED".equals(item.getStatus()));
        if (!allFinalized) {
            throw new ConflictException(INCOMPLETE_CODE,
                    "All tests must be finalized before the report can be generated");
        }
        repository.findFirstByLabOrderIdOrderByCreatedAtDesc(labOrderId)
                .filter(existing -> FINALIZED_STATUS.equals(existing.getStatus()))
                .ifPresent(existing -> {
                    throw new ConflictException(FINALIZED_CODE,
                            "A finalized report already exists for this order");
                });

        Instant now = Instant.now();
        LabReport entity = repository.findFirstByLabOrderIdOrderByCreatedAtDesc(labOrderId)
                .orElseGet(LabReport::new);
        entity.setLabOrderId(labOrderId);
        if (entity.getId() == null) {
            entity.setId(UUID.randomUUID());
            entity.setReportNumber(numberingService.next(SEQUENCE_TYPE,
                    order.getOrganizationId(), order.getBranchId(), NUMBER_PREFIX));
            entity.setCreatedAt(now);
        }
        byte[] pdf = pdfService.generate(order, entity.getReportNumber(), items);
        entity.setDocumentId(documentService.createLabReportDocument(
                order.getPatientId(), entity.getId(), entity.getReportNumber(), pdf));
        entity.setStatus(FINALIZED_STATUS);
        entity.setGeneratedAt(now);
        entity.setFinalizedAt(now);
        entity.setUpdatedAt(now);
        LabReport saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_REPORT_FINALIZED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        orderService.markReported(order.getId());
        return LabReportMapper.toResponse(saved, order.getOrderedByDoctorName());
    }

    @Transactional
    public LabReportResponse finalize(UUID reportId) {
        authorizationService.requirePermission("LAB_RESULT_FINALIZE");
        LabReport entity = requireReport(reportId);
        LabOrder order = orderService.requireOrder(entity.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        if (!FINALIZED_STATUS.equals(entity.getStatus())) {
            Instant now = Instant.now();
            entity.setStatus(FINALIZED_STATUS);
            if (entity.getFinalizedAt() == null) {
                entity.setFinalizedAt(now);
            }
            entity.setUpdatedAt(now);
            entity = repository.save(entity);
            auditService.record(AuditService.AuditEntry.of(
                    AUDIT_MODULE, "LAB_REPORT_FINALIZED", AUDIT_ENTITY_TYPE, entity.getId())
                    .withPatient(order.getPatientId()));
        }
        orderService.markReported(order.getId());
        return LabReportMapper.toResponse(entity, order.getOrderedByDoctorName());
    }

    @Transactional
    public LabReportResponse amend(UUID reportId) {
        authorizationService.requirePermission("LAB_RESULT_AMEND");
        LabReport entity = requireReport(reportId);
        LabOrder order = orderService.requireOrder(entity.getLabOrderId());
        authorizationService.requireOrganizationMatch(order.getOrganizationId());
        if (!FINALIZED_STATUS.equals(entity.getStatus())) {
            throw new ConflictException("INVALID_LAB_REPORT_STATE",
                    "Only a finalized report can be amended");
        }
        Instant now = Instant.now();
        entity.setStatus(AMENDED_STATUS);
        entity.setAmendedAt(now);
        entity.setUpdatedAt(now);
        LabReport saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "LAB_REPORT_AMENDED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return LabReportMapper.toResponse(saved, order.getOrderedByDoctorName());
    }

    private LabReport requireReport(UUID reportId) {
        return repository.findById(reportId).orElseThrow(() ->
                new ResourceNotFoundException(REPORT_NOT_FOUND_CODE, "Lab report not found"));
    }
}