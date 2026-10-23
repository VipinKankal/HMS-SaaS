package com.hms.modules.report.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.security.tenant.TenantContextScope;
import com.hms.modules.document.DocumentStorage;
import com.hms.modules.document.util.StorageKeyFactory;
import com.hms.modules.report.config.ReportProperties;
import com.hms.modules.report.dto.request.ReportExportRequest;
import com.hms.modules.report.dto.response.ReportColumn;
import com.hms.modules.report.dto.response.ReportDownloadResponse;
import com.hms.modules.report.dto.response.ReportExportResponse;
import com.hms.modules.report.entity.ReportDefinition;
import com.hms.modules.report.entity.ReportExport;
import com.hms.modules.report.mapper.ReportMapper;
import com.hms.modules.report.provider.ReportRegistry;
import com.hms.modules.report.repository.ReportExportRepository;
import com.hms.modules.report.security.ReportPermissions;
/**
 * Asynchronous, durable report exports (§42, §56, §58).
 *
 * <p>A request persists a {@code PENDING} {@link ReportExport} row under the caller's tenant scope
 * and audits the action. A tenant-preserving background worker claims and renders the export to
 * object storage through the shared storage provider; the database keeps only metadata and the
 * server-generated storage key. Access is granted only through short-lived signed tokens.</p>
 */
@Service
public class ReportExportService {

    private static final Logger log = LoggerFactory.getLogger(ReportExportService.class);

    private static final String AUDIT_MODULE = "REPORT";
    private static final String ENTITY_TYPE = "ReportExport";
    private static final String CSV_MIME_TYPE = "text/csv";
    private static final int MAX_ERROR_LENGTH = 2000;

    private final ReportExportRepository exportRepository;
    private final ReportRegistry registry;
    private final DocumentStorage storage;
    private final StorageKeyFactory keyFactory;
    private final ReportExportTokenService tokenService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final ReportProperties properties;

    public ReportExportService(ReportExportRepository exportRepository,
                               ReportRegistry registry,
                               DocumentStorage storage,
                               StorageKeyFactory keyFactory,
                               ReportExportTokenService tokenService,
                               AuthorizationService authorizationService,
                               AuditService auditService,
                               ObjectMapper objectMapper,
                               ReportProperties properties) {
        this.exportRepository = exportRepository;
        this.registry = registry;
        this.storage = storage;
        this.keyFactory = keyFactory;
        this.tokenService = tokenService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @Transactional
    public ReportExportResponse requestExport(String reportCode, ReportExportRequest request) {
        authorizationService.requirePermission(ReportPermissions.EXPORT);
        UUID organizationId = authorizationService.requireOrganizationId();
        ReportDefinition definition = registry.require(reportCode);
        authorizationService.requirePermission(definition.permission());

        Instant now = Instant.now();
        ReportExport export = new ReportExport();
        export.setOrganizationId(organizationId);
        export.setBranchId(authorizationService.currentUser().branch().orElse(null));
        export.setReportCode(definition.code());
        export.setStatus(ReportExport.STATUS_PENDING);
        export.setParameters(serializeFilters(request == null ? null : request.filters()));
        export.setAttemptCount(0);
        export.setRequestedBy(authorizationService.currentUserId());
        export.setCreatedAt(now);
        export.setUpdatedAt(now);
        ReportExport saved = exportRepository.save(export);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DATA_EXPORT_REQUESTED", ENTITY_TYPE, saved.getId())
                .withSnapshot(null, Map.of("reportCode", definition.code())));
        return ReportMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportExportResponse> listExports(int page, int size) {
        authorizationService.requirePermission(ReportPermissions.VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        return PageResponse.from(
                exportRepository.findAccessible(organizationId, authorizationService.currentUser().branch().orElse(null), PageRequests.of(page, size)),
                ReportMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ReportExportResponse getExport(UUID exportId) {
        authorizationService.requirePermission(ReportPermissions.VIEW);
        ReportExport export = requireExport(exportId, authorizationService.requireOrganizationId());
        return ReportMapper.toResponse(export);
    }

    @Transactional
    public ReportDownloadResponse issueDownload(UUID exportId) {
        authorizationService.requirePermission(ReportPermissions.DOWNLOAD);
        ReportExport export = requireExport(exportId, authorizationService.requireOrganizationId());
        requireCompleted(export);
        ReportExportTokenService.IssuedToken issued = tokenService.issue(exportId);
        String downloadUrl = "/api/v1/reports/exports/" + exportId + "/content?token=" + issued.token();
        return new ReportDownloadResponse(export.getFileName(), export.getMimeType(),
                export.getFileSize(), downloadUrl, issued.expiresAt());
    }

    @Transactional
    public ExportContent download(UUID exportId, String token) {
        authorizationService.requirePermission(ReportPermissions.DOWNLOAD);
        UUID tokenExportId = tokenService.verify(token);
        if (!exportId.equals(tokenExportId)) {
            throw new com.hms.common.exception.UnauthorizedException(
                    "REPORT_ACCESS_DENIED", "Report access token does not match the requested export");
        }
        ReportExport export = requireExport(exportId, authorizationService.requireOrganizationId());
        requireCompleted(export);
        byte[] content = storage.retrieve(export.getStorageKey());
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "DATA_EXPORT_DOWNLOADED", ENTITY_TYPE, exportId));
        return new ExportContent(export.getFileName(), export.getMimeType(), content);
    }

    /**
     * Drains due PENDING exports. Invoked by the tenant-preserving background worker (§56). Each
     * export is rendered under its own persisted tenant scope; a single failure never aborts the
     * batch.
     */
    @Transactional
    public int processPending(int batchSize) {
        if (batchSize <= 0) {
            return 0;
        }
        List<ReportExport> pending = exportRepository.findByStatusOrderByCreatedAtAsc(
                ReportExport.STATUS_PENDING, PageRequest.of(0, batchSize));
        int[] processed = {0};
        for (ReportExport export : pending) {
            // §56: every background job preserves the persisted tenant context of the row it
            // processes; the context is bound for the payload and always cleared afterwards.
            TenantContextScope.run(export.getOrganizationId(), export.getBranchId(), export.getRequestedBy(),
                    () -> {
                        export.setStatus(ReportExport.STATUS_PROCESSING);
                        export.setAttemptCount(export.getAttemptCount() + 1);
                        export.setUpdatedAt(Instant.now());
                        try {
                            render(export);
                            processed[0]++;
                        } catch (RuntimeException exception) {
                            log.warn("Report export {} failed: {}", export.getId(), exception.getMessage());
                            export.setStatus(ReportExport.STATUS_FAILED);
                            export.setErrorMessage(truncate(exception.getMessage()));
                            export.setUpdatedAt(Instant.now());
                        }
                        exportRepository.save(export);
                    });
        }
        return processed[0];
    }

    private void render(ReportExport export) {
        ReportDefinition definition = registry.find(export.getReportCode())
                .orElseThrow(() -> new BusinessValidationException(
                        "REPORT_NOT_FOUND", "Report is not available: " + export.getReportCode()));
        Map<String, String> filters = deserializeFilters(export.getParameters());

        StringBuilder csv = new StringBuilder();
        csv.append(header(definition)).append('\n');
        int rowCount = 0;
        int pageIndex = 0;
        int pageSize = properties.getExportPageSize() > 0 ? properties.getExportPageSize() : 1000;
        int maxRows = properties.getExportMaxRows() > 0 ? properties.getExportMaxRows() : 100_000;
        while (rowCount < maxRows) {
            Page<Map<String, Object>> page = definition.provider().search(
                    export.getOrganizationId(), export.getBranchId(), filters, PageRequest.of(pageIndex, pageSize));
            for (Map<String, Object> row : page.getContent()) {
                csv.append(csvRow(definition, row)).append('\n');
                rowCount++;
                if (rowCount >= maxRows) {
                    break;
                }
            }
            if (page.getContent().size() < pageSize || !page.hasNext()) {
                break;
            }
            pageIndex++;
        }

        byte[] content = csv.toString().getBytes(StandardCharsets.UTF_8);
        String fileName = export.getReportCode().toLowerCase(java.util.Locale.ROOT) + "-" + export.getId() + ".csv";
        String storageKey = keyFactory.newKey(export.getOrganizationId(), fileName);
        storage.store(storageKey, content);

        export.setStatus(ReportExport.STATUS_COMPLETED);
        export.setFileName(fileName);
        export.setMimeType(CSV_MIME_TYPE);
        export.setFileSize((long) content.length);
        export.setStorageProvider(storage.providerName());
        export.setStorageKey(storageKey);
        export.setChecksum(checksum(content));
        export.setRowCount(rowCount);
        export.setErrorMessage(null);
        export.setUpdatedAt(Instant.now());
        export.setCompletedAt(Instant.now());
    }

    private ReportExport requireExport(UUID exportId, UUID organizationId) {
        return exportRepository.findByIdAndOrganizationId(exportId, organizationId)
                .filter(export -> export.getBranchId() == null || authorizationService.currentUser().branch()
                        .filter(export.getBranchId()::equals).isPresent())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "REPORT_EXPORT_NOT_FOUND", "Report export not found"));
    }

    private static void requireCompleted(ReportExport export) {
        if (!ReportExport.STATUS_COMPLETED.equals(export.getStatus()) || export.getStorageKey() == null) {
            throw new BusinessValidationException("REPORT_EXPORT_NOT_READY",
                    "Report export is not available for download yet");
        }
    }

    private static String header(ReportDefinition definition) {
        StringBuilder builder = new StringBuilder();
        for (ReportColumn column : definition.columns()) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(csvValue(column.header()));
        }
        return builder.toString();
    }

    private static String csvRow(ReportDefinition definition, Map<String, Object> row) {
        StringBuilder builder = new StringBuilder();
        for (ReportColumn column : definition.columns()) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            Object value = row.get(column.key());
            builder.append(csvValue(value == null ? "" : value.toString()));
        }
        return builder.toString();
    }

    static public String csvValue(String value) {
        if (value == null) {
            return "";
        }
        // Quoting alone does not stop spreadsheet formula execution.
        String stripped = value.stripLeading();
        if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0
                || value.startsWith("\t") || value.startsWith("\r")) {
            value = "'" + value;
        }
        boolean quote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return quote ? "\"" + escaped + "\"" : escaped;
    }

    private String serializeFilters(Map<String, String> filters) {
        if (filters == null || filters.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(new LinkedHashMap<>(filters));
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new BusinessValidationException("REPORT_FILTERS_INVALID", "Report filters could not be processed");
        }
    }

    private Map<String, String> deserializeFilters(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() { });
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new BusinessValidationException("REPORT_FILTERS_INVALID", "Stored report filters could not be processed");
        }
    }

    private static String checksum(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content);
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                builder.append(Character.forDigit((value >> 4) & 0xF, 16));
                builder.append(Character.forDigit(value & 0xF, 16));
            }
            return builder.toString();
        } catch (java.security.NoSuchAlgorithmException exception) {
            return null;
        }
    }

    private static String truncate(String message) {
        if (message == null) {
            return "Report export failed";
        }
        return message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message;
    }

    /** Downloaded export content and its metadata. */
    public record ExportContent(String fileName, String mimeType, byte[] content) {
    }
}
