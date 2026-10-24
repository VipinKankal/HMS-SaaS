package com.hms.modules.staff.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.document.dto.response.DocumentResponse;
import com.hms.modules.document.service.DocumentService;
import com.hms.modules.document.dto.request.DocumentCreateRequest;
import com.hms.modules.staff.dto.request.StaffDocumentUploadRequest;
import com.hms.modules.staff.dto.request.StaffDocumentVerifyRequest;
import com.hms.modules.staff.dto.response.StaffDocumentResponse;
import com.hms.modules.staff.entity.StaffDocumentMetadata;
import com.hms.modules.staff.repository.StaffDocumentMetadataRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserBranchRepository;

/**
 * Staff document management layered on the existing document subsystem. Files are stored through
 * {@link DocumentService} (server-generated storage keys, no path exposure); this service stores the
 * staff-specific classification, verification status and expiry metadata. Listing is restricted to
 * the caller's branch scope.
 */
@Service
public class StaffDocumentService {

    private static final String AUDIT_MODULE = "STAFF_DOCUMENT";
    private static final String ENTITY_TYPE = "StaffDocumentMetadata";
    private static final String ENTITY_TYPE_DOCUMENT = "STAFF";
    private static final Duration EXPIRING_SOON = Duration.ofDays(30);
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final StaffScopeService scope;
    private final DocumentService documentService;
    private final StaffDocumentMetadataRepository metadataRepository;
    private final UserBranchRepository userBranchRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final StaffClinicalCredentialPolicy credentialPolicy;

    public StaffDocumentService(StaffScopeService scope,
                                DocumentService documentService,
                                StaffDocumentMetadataRepository metadataRepository,
                                UserBranchRepository userBranchRepository,
                                AuthorizationService authorizationService,
                                AuditService auditService,
                                StaffClinicalCredentialPolicy credentialPolicy) {
        this.scope = scope;
        this.documentService = documentService;
        this.metadataRepository = metadataRepository;
        this.userBranchRepository = userBranchRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.credentialPolicy = credentialPolicy;
    }

    @Transactional
    public StaffDocumentResponse upload(StaffDocumentUploadRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        User staff = scope.requireStaff(request.staffId());
        validateFile(request);
        DocumentResponse document = documentService.create(new DocumentCreateRequest(
                null, null, ENTITY_TYPE_DOCUMENT, staff.getId(), request.title(),
                request.fileName(), request.mimeType(), "PRIVATE", request.contentBase64()));
        UUID branchId = document.branchId() != null ? document.branchId() : primaryBranch(staff.getId());
        Instant now = Instant.now();
        StaffDocumentMetadata metadata = new StaffDocumentMetadata();
        metadata.setDocumentId(document.id());
        metadata.setOrganizationId(staff.getOrganizationId());
        metadata.setBranchId(branchId);
        metadata.setUserId(staff.getId());
        metadata.setCategory(request.category());
        metadata.setVerificationStatus(StaffDocumentMetadata.VERIFICATION_UNVERIFIED);
        metadata.setCreatedAt(now);
        metadata.setUpdatedAt(now);
        StaffDocumentMetadata saved = metadataRepository.save(metadata);
        metadataRepository.flush();
        credentialPolicy.refresh(staff.getId());
        audit(saved, "STAFF_DOCUMENT_UPLOADED");
        return toResponse(saved, document);
    }

    @Transactional(readOnly = true)
    public List<StaffDocumentResponse> list(UUID staffId) {
        authorizationService.requirePermission("USER_VIEW");
        User staff = scope.requireStaff(staffId);
        Set<UUID> scopedBranches = scope.scopedBranchIds();
        return metadataRepository.findByUserIdOrderByCreatedAtDesc(staff.getId()).stream()
                .filter(metadata -> scopedBranches.isEmpty() || scopedBranches.contains(metadata.getBranchId()))
                .map(metadata -> toResponse(metadata, null))
                .toList();
    }

    @Transactional
    public StaffDocumentResponse verify(UUID metadataId, StaffDocumentVerifyRequest request) {
        authorizationService.requirePermission("USER_UPDATE");
        StaffDocumentMetadata metadata = requireScoped(metadataId);
        Instant now = Instant.now();
        String status = request.verificationStatus().toUpperCase(java.util.Locale.ROOT);
        metadata.setVerificationStatus(status);
        if (StaffDocumentMetadata.VERIFICATION_VERIFIED.equals(status)) {
            metadata.setVerifiedBy(authorizationService.currentUserId());
            metadata.setVerifiedAt(now);
        } else if (StaffDocumentMetadata.VERIFICATION_REJECTED.equals(status)) {
            metadata.setVerifiedBy(null);
            metadata.setVerifiedAt(null);
        } else {
            metadata.setVerifiedBy(null);
            metadata.setVerifiedAt(null);
        }
        metadata.setExpiresAt(request.expiresAt());
        metadata.setUpdatedAt(now);
        StaffDocumentMetadata saved = metadataRepository.save(metadata);
        metadataRepository.flush();
        credentialPolicy.refresh(metadata.getUserId());
        audit(saved, "STAFF_DOCUMENT_VERIFICATION_UPDATED");
        return toResponse(saved, null);
    }

    @Transactional
    public void delete(UUID metadataId) {
        authorizationService.requirePermission("USER_UPDATE");
        StaffDocumentMetadata metadata = requireScoped(metadataId);
        documentService.archive(metadata.getDocumentId());
        metadataRepository.delete(metadata);
        metadataRepository.flush();
        credentialPolicy.refresh(metadata.getUserId());
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "STAFF_DOCUMENT_DELETED",
                        ENTITY_TYPE, metadataId)
                .withOrganization(metadata.getOrganizationId()));
    }

    private StaffDocumentMetadata requireScoped(UUID metadataId) {
        StaffDocumentMetadata metadata = metadataRepository.findById(metadataId)
                .orElseThrow(() -> new ResourceNotFoundException("STAFF_DOCUMENT_NOT_FOUND",
                        "Staff document not found"));
        scope.requireStaff(metadata.getUserId());
        return metadata;
    }

    private UUID primaryBranch(UUID staffId) {
        return userBranchRepository.findByUserIdAndStatus(staffId, STATUS_ACTIVE).stream()
.map(userBranch -> userBranch.getBranchId()).findFirst()
                .orElseGet(() -> authorizationService.currentUser().branch().orElse(null));
    }

    private static void validateFile(StaffDocumentUploadRequest request) {
        String encoded = request.contentBase64();
        if (encoded == null || encoded.length() > 7_000_000) invalidFile();
        byte[] bytes;
        try { bytes = java.util.Base64.getDecoder().decode(encoded); }
        catch (IllegalArgumentException ex) { invalidFile(); return; }
        if (bytes.length == 0 || bytes.length > 5 * 1024 * 1024) invalidFile();
        String name = request.fileName().toLowerCase(java.util.Locale.ROOT);
        boolean pdf = "application/pdf".equals(request.mimeType()) && name.endsWith(".pdf")
                && bytes.length >= 5 && new String(bytes, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-");
        boolean png = "image/png".equals(request.mimeType()) && name.endsWith(".png")
                && bytes.length >= 8 && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
        boolean jpeg = "image/jpeg".equals(request.mimeType()) && (name.endsWith(".jpg") || name.endsWith(".jpeg"))
                && bytes.length >= 3 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8 && bytes[2] == (byte) 0xff;
        if (!pdf && !png && !jpeg) invalidFile();
    }

    private static void invalidFile() {
        throw new com.hms.common.exception.BusinessValidationException("STAFF_DOCUMENT_INVALID",
                "Select a nonempty PDF, JPEG or PNG file up to 5 MB with matching content and extension");
    }

    private void audit(StaffDocumentMetadata metadata, String action) {
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, action, ENTITY_TYPE, metadata.getId())
                .withOrganization(metadata.getOrganizationId())
                .withSnapshot(null, java.util.Map.of("category", metadata.getCategory(),
                        "verificationStatus", metadata.getVerificationStatus())));
    }

    private static StaffDocumentResponse toResponse(StaffDocumentMetadata metadata, DocumentResponse document) {
        Instant now = Instant.now();
        boolean expired = metadata.getExpiresAt() != null && metadata.getExpiresAt().isBefore(now);
        boolean expiringSoon = !expired && metadata.getExpiresAt() != null
                && metadata.getExpiresAt().isBefore(now.plus(EXPIRING_SOON));
        return new StaffDocumentResponse(
                metadata.getId(),
                metadata.getDocumentId(),
                metadata.getUserId(),
                metadata.getBranchId(),
                metadata.getCategory(),
                document == null ? null : document.title(),
                document == null ? null : document.fileName(),
                document == null ? null : document.mimeType(),
                document == null ? null : document.fileSize(),
                metadata.getVerificationStatus(),
                metadata.getVerifiedAt(),
                metadata.getExpiresAt(),
                expired,
                expiringSoon,
                metadata.getCreatedAt(),
                metadata.getUpdatedAt());
    }
}
