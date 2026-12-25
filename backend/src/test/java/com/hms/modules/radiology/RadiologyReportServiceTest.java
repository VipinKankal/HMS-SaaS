package com.hms.modules.radiology;

import com.hms.modules.radiology.policy.RadiologyReportStatusTransitionPolicy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.radiology.dto.request.RadiologyReportRequest;
import com.hms.modules.radiology.dto.response.RadiologyReportResponse;
import com.hms.modules.radiology.entity.RadiologyOrder;
import com.hms.modules.radiology.entity.RadiologyReport;
import com.hms.modules.radiology.entity.RadiologyStudy;
import com.hms.modules.radiology.repository.RadiologyReportRepository;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyReportService;
import com.hms.modules.radiology.service.RadiologyStudyService;
@ExtendWith(MockitoExtension.class)
class RadiologyReportServiceTest {
    @Mock com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy;

    @Mock
    private RadiologyReportRepository repository;

    @Mock
    private RadiologyStudyService studyService;

    @Mock
    private RadiologyOrderService orderService;

    @Mock
    private RadiologyReportStatusTransitionPolicy transitionPolicy;

    @Mock
    private NumberingService numberingService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RadiologyReportService service;

    @Test
    void reportLookupRequiresRadiologyReportViewPermission() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requirePermission("RADIOLOGY_REPORT_VIEW");

        assertThatThrownBy(() -> service.getByStudy(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(studyService);
    }

    @Test
    void createPreliminaryBuildsReportWithNumbering() {
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID radiologistId = UUID.randomUUID();

        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        study.setStatus("COMPLETED");
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(organizationId);
        order.setBranchId(branchId);
        order.setPatientId(patientId);

        when(studyService.requireStudy(studyId)).thenReturn(study);
        when(orderService.requireOrder(orderId)).thenReturn(order);
        when(authorizationService.currentUserId()).thenReturn(radiologistId);
        when(numberingService.next("RADIOLOGY_REPORT", organizationId, branchId, "RRPT-"))
                .thenReturn("RRPT-000001");
        when(repository.save(any(RadiologyReport.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyReportRequest request = new RadiologyReportRequest("no acute findings", "normal");
        RadiologyReportResponse response = service.createPreliminary(studyId, request);

        assertThat(response.reportNumber()).isEqualTo("RRPT-000001");
        assertThat(response.status()).isEqualTo("PRELIMINARY");
        assertThat(response.radiologistId()).isEqualTo(radiologistId);
        assertThat(response.findings()).isEqualTo("no acute findings");
        assertThat(response.preliminaryAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createPreliminaryRejectsStudyNotCompleted() {
        UUID studyId = UUID.randomUUID();
        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(UUID.randomUUID());
        study.setStatus("IN_PROGRESS");
        when(studyService.requireStudy(studyId)).thenReturn(study);

        RadiologyReportRequest request = new RadiologyReportRequest("findings", "impression");

        assertThatThrownBy(() -> service.createPreliminary(studyId, request))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyReport.class));
    }

    @Test
    void createPreliminaryRejectsExistingReport() {
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        study.setStatus("COMPLETED");
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(UUID.randomUUID());
        order.setBranchId(UUID.randomUUID());
        when(studyService.requireStudy(studyId)).thenReturn(study);
        when(orderService.requireOrder(orderId)).thenReturn(order);
        when(repository.findFirstByRadiologyStudyIdOrderByCreatedAtDesc(studyId))
                .thenReturn(Optional.of(new RadiologyReport()));

        RadiologyReportRequest request = new RadiologyReportRequest("findings", "impression");

        assertThatThrownBy(() -> service.createPreliminary(studyId, request))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyReport.class));
    }

    @Test
    void updateRequiresNonFinalizedStatus() {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        RadiologyReport report = new RadiologyReport();
        report.setId(reportId);
        report.setRadiologyStudyId(studyId);
        report.setStatus("FINALIZED");
        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        when(repository.findById(reportId)).thenReturn(Optional.of(report));
        when(studyService.requireStudy(studyId)).thenReturn(study);
        when(orderService.requireOrder(orderId)).thenReturn(order);

        RadiologyReportRequest request = new RadiologyReportRequest("new findings", "impression");

        assertThatThrownBy(() -> service.update(reportId, request))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(RadiologyReport.class));
    }

    @Test
    void updateAppliesChangesOnPreliminaryReport() {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();

        RadiologyReport report = new RadiologyReport();
        report.setId(reportId);
        report.setRadiologyStudyId(studyId);
        report.setStatus("PRELIMINARY");

        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(UUID.randomUUID());
        order.setPatientId(patientId);

        when(repository.findById(reportId)).thenReturn(Optional.of(report));
        when(studyService.requireStudy(studyId)).thenReturn(study);
        when(orderService.requireOrder(orderId)).thenReturn(order);
        when(repository.save(any(RadiologyReport.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RadiologyReportRequest request = new RadiologyReportRequest("updated findings", "updated impression");
        RadiologyReportResponse response = service.update(reportId, request);

        assertThat(response.findings()).isEqualTo("updated findings");
        assertThat(response.status()).isEqualTo("PRELIMINARY");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void finalizeAppliesPermissionAndTransitionAndReportsOrder() {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();

        RadiologyReport report = new RadiologyReport();
        report.setId(reportId);
        report.setRadiologyStudyId(studyId);
        report.setStatus("PRELIMINARY");

        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(UUID.randomUUID());
        order.setPatientId(patientId);

        when(repository.findById(reportId)).thenReturn(Optional.of(report));
        when(repository.save(any(RadiologyReport.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(studyService.requireStudy(studyId)).thenReturn(study);
        when(orderService.requireOrder(orderId)).thenReturn(order);
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        RadiologyReportResponse response = service.finalize(reportId);

        assertThat(response.status()).isEqualTo("FINALIZED");
        assertThat(response.finalizedAt()).isNotNull();
        verify(authorizationService).requirePermission("RADIOLOGY_REPORT_FINALIZE");
        verify(orderService).advanceStatus(orderId, "REPORTED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void finalizeRequiresPermission() {
        UUID reportId = UUID.randomUUID();
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: RADIOLOGY_REPORT_FINALIZE"))
                .when(authorizationService).requirePermission("RADIOLOGY_REPORT_FINALIZE");

        assertThatThrownBy(() -> service.finalize(reportId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).save(any(RadiologyReport.class));
    }

    @Test
    void amendAppliesPermissionAndTransition() {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        RadiologyReport report = new RadiologyReport();
        report.setId(reportId);
        report.setRadiologyStudyId(studyId);
        report.setStatus("FINALIZED");

        RadiologyStudy study = new RadiologyStudy();
        study.setId(studyId);
        study.setRadiologyOrderId(orderId);
        RadiologyOrder order = new RadiologyOrder();
        order.setId(orderId);
        order.setOrganizationId(UUID.randomUUID());
        order.setPatientId(UUID.randomUUID());

        when(repository.findById(reportId)).thenReturn(Optional.of(report));
        when(repository.save(any(RadiologyReport.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(studyService.requireStudy(studyId)).thenReturn(study);
        when(orderService.requireOrder(orderId)).thenReturn(order);

        RadiologyReportResponse response = service.amend(reportId);

        assertThat(response.status()).isEqualTo("AMENDED");
        assertThat(response.amendedAt()).isNotNull();
        verify(authorizationService).requirePermission("RADIOLOGY_REPORT_AMEND");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void amendRequiresPermission() {
        UUID reportId = UUID.randomUUID();
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: RADIOLOGY_REPORT_AMEND"))
                .when(authorizationService).requirePermission("RADIOLOGY_REPORT_AMEND");

        assertThatThrownBy(() -> service.amend(reportId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).save(any(RadiologyReport.class));
    }
}
