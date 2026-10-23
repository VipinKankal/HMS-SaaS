package com.hms.modules.report;

import com.hms.modules.report.provider.ReportRegistry;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.document.DocumentStorage;
import com.hms.modules.document.util.StorageKeyFactory;
import com.hms.modules.report.config.ReportProperties;
import com.hms.modules.report.dto.request.ReportExportRequest;
import com.hms.modules.report.dto.response.ReportColumn;
import com.hms.modules.report.dto.response.ReportDownloadResponse;
import com.hms.modules.report.dto.response.ReportExportResponse;
import com.hms.modules.report.entity.ReportDefinition;
import com.hms.modules.report.entity.ReportExport;
import com.hms.modules.report.repository.ReportExportRepository;
import com.hms.modules.report.security.ReportPermissions;
import com.hms.modules.report.service.ReportDataProvider;
import com.hms.modules.report.service.ReportExportService;
import com.hms.modules.report.service.ReportExportTokenService;
@ExtendWith(MockitoExtension.class)
class ReportExportServiceTest {

    @Mock private ReportExportRepository exportRepository;
    @Mock private ReportRegistry registry;
    @Mock private DocumentStorage storage;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;
    @Mock private ReportDataProvider provider;

    private ReportExportTokenService tokenService;
    private ReportExportService service;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        ReportProperties properties = new ReportProperties();
        properties.setAccessSecret("report-service-test-secret-0123456789");
        properties.setAccessTokenTtlSeconds(60);
        tokenService = new ReportExportTokenService(properties);
        lenient().when(storage.providerName()).thenReturn("local");
        service = new ReportExportService(exportRepository, registry, storage, new StorageKeyFactory(),
                tokenService, authorizationService, auditService, new ObjectMapper(), properties);
    }

    private AuthenticatedUser user() {
        return new AuthenticatedUser(userId, UUID.randomUUID(), organizationId, branchId,
                Set.of(), Set.of(), 1L);
    }

    private void stubIdentity() {
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.currentUser()).thenReturn(user());
        lenient().when(authorizationService.currentUserId()).thenReturn(userId);
    }

    private ReportDefinition definition() {
        return new ReportDefinition(ReportRegistry.PATIENT_REGISTER, "Patient Register", "PATIENT",
                ReportPermissions.VIEW,
                List.of(new ReportColumn("uhid", "UHID"), new ReportColumn("status", "Status")),
                provider);
    }

    @Test
    void csvEscapingNeutralizesFormulaInjectionAndPreservesQuotedText() {
        assertThat(ReportExportService.csvValue("=HYPERLINK(\"https://example.test\")")).startsWith("\"'=HYPERLINK");
        assertThat(ReportExportService.csvValue("  +1+1")).startsWith("'");
        assertThat(ReportExportService.csvValue("@SUM(1)")).startsWith("'");
        assertThat(ReportExportService.csvValue("a,b")).isEqualTo("\"a,b\"");
    }

    @Test
    void requestExportPersistsPendingJobAndAudits() {
        stubIdentity();
        when(registry.require(ReportRegistry.PATIENT_REGISTER)).thenReturn(definition());
        when(exportRepository.save(any(ReportExport.class))).thenAnswer(invocation -> {
            ReportExport export = invocation.getArgument(0);
            if (export.getId() == null) {
                export.setId(UUID.randomUUID());
            }
            return export;
        });

        ReportExportResponse response = service.requestExport(ReportRegistry.PATIENT_REGISTER,
                new ReportExportRequest(Map.of("status", "ACTIVE")));

        assertThat(response.status()).isEqualTo(ReportExport.STATUS_PENDING);
        assertThat(response.id()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
        verify(storage, never()).store(any(), any());
    }

    @Test
    void processPendingRendersCsvAndCompletesExport() {
        ReportExport export = new ReportExport();
        export.setId(UUID.randomUUID());
        export.setOrganizationId(organizationId);
        export.setReportCode(ReportRegistry.PATIENT_REGISTER);
        export.setStatus(ReportExport.STATUS_PENDING);
        export.setCreatedAt(Instant.now());
        export.setUpdatedAt(Instant.now());
        when(exportRepository.findByStatusOrderByCreatedAtAsc(eq(ReportExport.STATUS_PENDING), any(Pageable.class)))
                .thenReturn(List.of(export));
        when(registry.find(ReportRegistry.PATIENT_REGISTER)).thenReturn(Optional.of(definition()));
        Page<Map<String, Object>> page = new PageImpl<>(
                List.of(Map.of("uhid", "U-1", "status", "ACTIVE"), Map.of("uhid", "U-2", "status", "ACTIVE")),
                PageRequest.of(0, 1000), 2);
        when(provider.search(any(), any(), any(), any())).thenReturn(page);

        int processed = service.processPending(5);

        assertThat(processed).isEqualTo(1);
        assertThat(export.getStatus()).isEqualTo(ReportExport.STATUS_COMPLETED);
        assertThat(export.getRowCount()).isEqualTo(2);
        assertThat(export.getChecksum()).hasSize(64);
        assertThat(export.getFileName()).endsWith(".csv");
        assertThat(export.getStorageKey()).isNotBlank();
        assertThat(export.getCompletedAt()).isNotNull();

        ArgumentCaptor<byte[]> content = ArgumentCaptor.forClass(byte[].class);
        verify(storage).store(any(String.class), content.capture());
        String csv = new String(content.getValue(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("UHID,Status");
        assertThat(csv).contains("U-1,ACTIVE");
        verify(exportRepository).save(export);
    }

    @Test
    void processPendingMarksExportFailedWhenRenderingFails() {
        ReportExport export = new ReportExport();
        export.setId(UUID.randomUUID());
        export.setOrganizationId(organizationId);
        export.setReportCode(ReportRegistry.PATIENT_REGISTER);
        export.setStatus(ReportExport.STATUS_PENDING);
        when(exportRepository.findByStatusOrderByCreatedAtAsc(eq(ReportExport.STATUS_PENDING), any(Pageable.class)))
                .thenReturn(List.of(export));
        when(registry.find(ReportRegistry.PATIENT_REGISTER)).thenReturn(Optional.of(definition()));
        when(provider.search(any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("report source unavailable"));

        int processed = service.processPending(5);

        assertThat(processed).isZero();
        assertThat(export.getStatus()).isEqualTo(ReportExport.STATUS_FAILED);
        assertThat(export.getErrorMessage()).contains("report source unavailable");
        verify(storage, never()).store(any(), any());
    }

    @Test
    void issueDownloadRejectsExportThatIsNotComplete() {
        UUID exportId = UUID.randomUUID();
        ReportExport export = new ReportExport();
        export.setId(exportId);
        export.setOrganizationId(organizationId);
        export.setStatus(ReportExport.STATUS_PENDING);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(exportRepository.findByIdAndOrganizationId(exportId, organizationId)).thenReturn(Optional.of(export));

        assertThatThrownBy(() -> service.issueDownload(exportId))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void issueDownloadReturnsShortLivedGrantForCompletedExport() {
        UUID exportId = UUID.randomUUID();
        ReportExport export = completed(exportId);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(exportRepository.findByIdAndOrganizationId(exportId, organizationId)).thenReturn(Optional.of(export));

        ReportDownloadResponse response = service.issueDownload(exportId);

        assertThat(response.downloadUrl()).contains("/api/v1/reports/exports/" + exportId + "/content?token=");
        assertThat(response.expiresAt()).isNotNull();
    }

    @Test
    void downloadRejectsTokenForDifferentExport() {
        String token = tokenService.issue(UUID.randomUUID()).token();

        assertThatThrownBy(() -> service.download(UUID.randomUUID(), token))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void downloadRequiresOwnershipAndReturnsStoredContent() {
        UUID exportId = UUID.randomUUID();
        ReportExport export = completed(exportId);
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(exportRepository.findByIdAndOrganizationId(exportId, organizationId)).thenReturn(Optional.of(export));
        when(storage.retrieve("org/o/2026/10/export.csv"))
                .thenReturn("data".getBytes(StandardCharsets.UTF_8));

        ReportExportService.ExportContent content = service.download(exportId,
                tokenService.issue(exportId).token());

        assertThat(content.fileName()).isEqualTo("patient-register.csv");
        assertThat(content.content()).isEqualTo("data".getBytes(StandardCharsets.UTF_8));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    private ReportExport completed(UUID exportId) {
        ReportExport export = new ReportExport();
        export.setId(exportId);
        export.setOrganizationId(organizationId);
        export.setReportCode(ReportRegistry.PATIENT_REGISTER);
        export.setStatus(ReportExport.STATUS_COMPLETED);
        export.setStorageKey("org/o/2026/10/export.csv");
        export.setFileName("patient-register.csv");
        export.setMimeType("text/csv");
        export.setFileSize(4L);
        return export;
    }
}
