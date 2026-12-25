package com.hms.modules.radiology.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.radiology.dto.request.RadiologyReportRequest;
import com.hms.modules.radiology.dto.response.RadiologyReportResponse;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyReport;
import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.mapper.RadiologyReportMapper;
import com.hms.modules.radiology.policy.RadiologyReportStatusTransitionPolicy;
import com.hms.modules.radiology.repository.RadiologyReportRepository;
@Service
public class RadiologyReportService {

    private static final String NOT_FOUND_CODE = "RADIOLOGY_REPORT_NOT_FOUND";
    private static final String STUDY_NOT_COMPLETED_CODE = "RADIOLOGY_STUDY_NOT_COMPLETED";
    private static final String REPORT_FINALIZED_CODE = "RADIOLOGY_REPORT_FINALIZED";
    private static final String PERMISSION_FINALIZE = "RADIOLOGY_REPORT_FINALIZE";
    private static final String PERMISSION_AMEND = "RADIOLOGY_REPORT_AMEND";
    private static final String AUDIT_MODULE = "RADIOLOGY";
    private static final String AUDIT_ENTITY_TYPE = "RadiologyReport";
    private static final String SEQUENCE_TYPE = "RADIOLOGY_REPORT";
    private static final String REPORT_PREFIX = "RRPT-";
    private static final String STATUS_PRELIMINARY = "PRELIMINARY";
    private static final String STATUS_FINALIZED = "FINALIZED";
    private static final String STATUS_AMENDED = "AMENDED";
    private static final String STUDY_STATUS_COMPLETED = "COMPLETED";
    private static final String ORDER_STATUS_REPORTED = "REPORTED";

    private final RadiologyReportRepository repository;
    private final RadiologyStudyService studyService;
    private final RadiologyOrderService orderService;
    private final RadiologyReportStatusTransitionPolicy transitionPolicy;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy;

    public RadiologyReportService(RadiologyReportRepository repository,
                                  RadiologyStudyService studyService,
                                  RadiologyOrderService orderService,
                                  RadiologyReportStatusTransitionPolicy transitionPolicy,
                                  NumberingService numberingService,
                                  AuthorizationService authorizationService,
                                  AuditService auditService,
                                  com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy) {
        this.repository = repository;
        this.studyService = studyService;
        this.orderService = orderService;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.credentialPolicy = credentialPolicy;
    }

    @Transactional(readOnly = true)
    public RadiologyReportResponse getByStudy(UUID studyId) {
        authorizationService.requirePermission("RADIOLOGY_REPORT_VIEW");
        studyService.requireStudy(studyId);
        RadiologyReport report = repository.findFirstByRadiologyStudyIdOrderByCreatedAtDesc(studyId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology report not found"));
        return RadiologyReportMapper.toResponse(report);
    }

    @Transactional
    public RadiologyReportResponse createPreliminary(UUID studyId, RadiologyReportRequest request) {
        authorizationService.requirePermission(PERMISSION_FINALIZE);
        RadiologyStudy study = studyService.requireStudy(studyId);
        if (!STUDY_STATUS_COMPLETED.equals(study.getStatus())) {
            throw new ConflictException(STUDY_NOT_COMPLETED_CODE,
                    "A radiology report can only be created after the study is completed");
        }
        RadiologyOrder order = orderService.requireOrder(study.getRadiologyOrderId());
        if (repository.findFirstByRadiologyStudyIdOrderByCreatedAtDesc(studyId).isPresent()) {
            throw new ConflictException("RADIOLOGY_REPORT_ALREADY_EXISTS",
                    "A radiology report already exists for this study; update it instead");
        }
        RadiologyReport entity = new RadiologyReport();
        RadiologyReportMapper.apply(entity, request);
        entity.setRadiologyStudyId(studyId);
        entity.setRadiologistId(authorizationService.currentUserId());
        entity.setReportNumber(numberingService.next(SEQUENCE_TYPE, order.getOrganizationId(),
                order.getBranchId(), REPORT_PREFIX));
        entity.setStatus(STATUS_PRELIMINARY);
        Instant now = Instant.now();
        entity.setPreliminaryAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        RadiologyReport saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_REPORT_CREATED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId())
                .withSnapshot(null, request));
        return RadiologyReportMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyReportResponse update(UUID reportId, RadiologyReportRequest request) {
        authorizationService.requirePermission(PERMISSION_FINALIZE);
        RadiologyReport report = require(reportId);
        if (STATUS_FINALIZED.equals(report.getStatus())) {
            throw new ConflictException(REPORT_FINALIZED_CODE,
                    "A finalized radiology report must be amended before it can be updated");
        }
        RadiologyReportMapper.apply(report, request);
        report.setUpdatedAt(Instant.now());
        RadiologyReport saved = repository.save(report);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_REPORT_UPDATED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(orderFor(report).getPatientId())
                .withSnapshot(null, request));
        return RadiologyReportMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyReportResponse finalize(UUID reportId) {
        authorizationService.requirePermission(PERMISSION_FINALIZE);
        credentialPolicy.requireVerified(authorizationService.currentUserId());
        RadiologyReport report = require(reportId);
        transitionPolicy.validate(report.getStatus(), STATUS_FINALIZED);
        if (report.getRadiologistId() == null) {
            report.setRadiologistId(authorizationService.currentUserId());
        }
        report.setStatus(STATUS_FINALIZED);
        report.setFinalizedAt(Instant.now());
        report.setUpdatedAt(Instant.now());
        RadiologyReport saved = repository.save(report);
        RadiologyOrder order = orderFor(saved);
        orderService.advanceStatus(order.getId(), ORDER_STATUS_REPORTED);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_REPORT_FINALIZED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(order.getPatientId()));
        return RadiologyReportMapper.toResponse(saved);
    }

    @Transactional
    public RadiologyReportResponse amend(UUID reportId) {
        authorizationService.requirePermission(PERMISSION_AMEND);
        credentialPolicy.requireVerified(authorizationService.currentUserId());
        RadiologyReport report = require(reportId);
        transitionPolicy.validate(report.getStatus(), STATUS_AMENDED);
        report.setStatus(STATUS_AMENDED);
        report.setAmendedAt(Instant.now());
        report.setUpdatedAt(Instant.now());
        RadiologyReport saved = repository.save(report);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "RADIOLOGY_REPORT_AMENDED", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(orderFor(saved).getPatientId()));
        return RadiologyReportMapper.toResponse(saved);
    }

    private RadiologyOrder orderFor(RadiologyReport report) {
        return orderService.requireOrder(studyService.requireStudy(report.getRadiologyStudyId()).getRadiologyOrderId());
    }

    private RadiologyReport require(UUID reportId) {
        RadiologyReport report = repository.findById(reportId).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Radiology report not found"));
        orderFor(report);
        return report;
    }
}
