package com.hms.modules.document.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.document.dto.response.DocumentResponse;
import com.hms.modules.document.service.DocumentService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/patients/{patientId}/documents")
public class PatientDocumentController {

    private final DocumentService service;

    public PatientDocumentController(DocumentService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<DocumentResponse>> upload(
            @PathVariable UUID patientId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "documentType", required = false) String documentType,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createPatientIdProof(patientId, documentType, file, idempotencyKey),
                "Patient document uploaded", requestId));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<DocumentResponse>>> list(
            @PathVariable UUID patientId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listPatientIdProofs(patientId), "Patient documents retrieved", requestId));
    }

    @GetMapping("/{documentId}")
    public ResponseEntity<byte[]> view(
            @PathVariable UUID patientId,
            @PathVariable UUID documentId) {
        DocumentService.DownloadContent content = service.viewPatientIdProof(patientId, documentId);
        String mimeType = content.mimeType() == null
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE : content.mimeType();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, mimeType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + sanitize(content.fileName()) + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(content.content());
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID patientId,
            @PathVariable UUID documentId) {
        service.deletePatientIdProof(patientId, documentId);
        return ResponseEntity.noContent().build();
    }

    private static String sanitize(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "document";
        }
        return fileName.replaceAll("[\\r\\n\"]", "_");
    }
}
