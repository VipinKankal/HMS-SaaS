package com.hms.modules.document.controller;



import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.document.dto.request.DocumentCreateRequest;
import com.hms.modules.document.dto.request.DocumentVersionRequest;
import com.hms.modules.document.dto.response.DocumentDownloadResponse;
import com.hms.modules.document.dto.response.DocumentResponse;
import com.hms.modules.document.dto.response.DocumentVersionResponse;
import com.hms.modules.document.service.DocumentService;
/**
 * Document management endpoints (§40, §58). Every operation is authenticated, tenant-scoped,
 * permission-guarded and audited by {@link DocumentService}. File access is only granted through
 * short-lived signed tokens.
 */
@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }
    @PostMapping
    public ResponseEntity<ApiResponse<DocumentResponse>> create(
            @Valid @RequestBody DocumentCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Document created", requestId));
    }
    @PostMapping("/{documentId}/versions")
    public ResponseEntity<ApiResponse<DocumentResponse>> addVersion(
            @PathVariable UUID documentId,
            @Valid @RequestBody DocumentVersionRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.addVersion(documentId, request), "Document version added", requestId));
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DocumentResponse>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(page, size), "Documents retrieved", requestId));
    }
    @GetMapping("/{documentId}")
    public ResponseEntity<ApiResponse<DocumentResponse>> get(
            @PathVariable UUID documentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(documentId), "Document retrieved", requestId));
    }
    @GetMapping("/patients/{patientId}")
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> listForPatient(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listForPatient(patientId), "Patient documents retrieved", requestId));
    }
    @GetMapping("/entity")
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> listForEntity(
            @RequestParam String entityType,
            @RequestParam UUID entityId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listForEntity(entityType, entityId), "Entity documents retrieved", requestId));
    }
    @PostMapping("/{documentId}/archive")
    public ResponseEntity<ApiResponse<DocumentResponse>> archive(
            @PathVariable UUID documentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.archive(documentId), "Document archived", requestId));
    }
    @PostMapping("/{documentId}/download")
    public ResponseEntity<ApiResponse<DocumentDownloadResponse>> issueDownload(
            @PathVariable UUID documentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issueDownload(documentId), "Document access granted", requestId));
    }
    @GetMapping("/{documentId}/download")
    public ResponseEntity<ApiResponse<DocumentDownloadResponse>> download(
            @PathVariable UUID documentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.issueDownload(documentId), "Document access granted", requestId));
    }
    @GetMapping("/{documentId}/versions")
    public ResponseEntity<ApiResponse<List<DocumentVersionResponse>>> listVersions(
            @PathVariable UUID documentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listVersions(documentId), "Document versions retrieved", requestId));
    }
    @GetMapping("/{documentId}/content")
    public ResponseEntity<byte[]> content(
            @PathVariable UUID documentId,
            @RequestParam String token) {
        DocumentService.DownloadContent content = service.download(documentId, token);
        String mimeType = content.mimeType() == null || content.mimeType().isBlank()
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE : content.mimeType();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, mimeType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + sanitize(content.fileName()) + "\"")
                .body(content.content());
    }

    private static String sanitize(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "document";
        }
        return fileName.replaceAll("[\\r\\n\"]", "_");
    }
}
