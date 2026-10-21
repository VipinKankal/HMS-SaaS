package com.hms.modules.document.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.document.DocumentStorage;
import com.hms.modules.document.dto.request.DocumentCreateRequest;
import com.hms.modules.document.dto.request.DocumentVersionRequest;
import com.hms.modules.document.dto.response.DocumentDownloadResponse;
import com.hms.modules.document.dto.response.DocumentResponse;
import com.hms.modules.document.dto.response.DocumentVersionResponse;
import com.hms.modules.document.entity.Document;
import com.hms.modules.document.entity.DocumentVersion;
import com.hms.modules.document.mapper.DocumentMapper;
import com.hms.modules.document.repository.DocumentRepository;
import com.hms.modules.document.repository.DocumentTypeRepository;
import com.hms.modules.document.repository.DocumentVersionRepository;
import com.hms.modules.document.util.StorageKeyFactory;
/**
 * Document management service (§40, §58).
 *
 * <p>Flow: business record finalized -> generate/store file -> persist metadata -> persist an
 * immutable version -> grant controlled access. Every mutation and read is tenant-scoped,
 * permission-guarded and audited. File keys are server-generated; the database stores only
 * metadata and the storage key.</p>
 */
@Service
public class DocumentService {

    static final String PERMISSION_VIEW = "DOCUMENT_VIEW";
    static final String PERMISSION_UPLOAD = "DOCUMENT_UPLOAD";
    static final String PERMISSION_DELETE = "DOCUMENT_DELETE";
    static final String PERMISSION_DOWNLOAD = "DOCUMENT_DOWNLOAD";

    private static final String AUDIT_MODULE = "DOCUMENT";
    private static final String ENTITY_TYPE = "Document";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_ARCHIVED = "ARCHIVED";
    private static final String DEFAULT_VISIBILITY = "PRIVATE";
    private static final String NOT_FOUND_CODE = "DOCUMENT_NOT_FOUND";
    private static final String CONTENT_INVALID_CODE = "DOCUMENT_CONTENT_INVALID";

    private final DocumentRepository documentRepository;
    private final DocumentVersionRepository versionRepository;
    private final DocumentTypeRepository documentTypeRepository;
    private final DocumentStorage storage;
    private final StorageKeyFactory keyFactory;
    private final DocumentAccessTokenService tokenService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final com.hms.modules.patient.repository.PatientRepository patientRepository;

    public DocumentService(DocumentRepository documentRepository,
                           DocumentVersionRepository versionRepository,
                           DocumentTypeRepository documentTypeRepository,
                           DocumentStorage storage,
                           StorageKeyFactory keyFactory,
                           DocumentAccessTokenService tokenService,
                           AuthorizationService authorizationService,
                           AuditService auditService,
                           com.hms.modules.patient.repository.PatientRepository patientRepository) {
        this.documentRepository = documentRepository;
        this.versionRepository = versionRepository;
        this.documentTypeRepository = documentTypeRepository;
        this.storage = storage;
        this.keyFactory = keyFactory;
        this.tokenService = tokenService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.patientRepository = patientRepository;
    }

    @Transactional
    public DocumentResponse create(DocumentCreateRequest request) {
        authorizationService.requirePermission(PERMISSION_UPLOAD);
        UUID organizationId = authorizationService.requireOrganizationId();
        if (request.patientId() != null) {
            patientRepository.findById(request.patientId())
                    .filter(patient -> organizationId.equals(patient.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found"));
        }
        byte[] content = decode(request.contentBase64());
        if (request.documentTypeId() != null) {
            requireDocumentType(request.documentTypeId(), organizationId);
        }
        String storageKey = keyFactory.newKey(organizationId, request.fileName());
        storage.store(storageKey, content);

        Instant now = Instant.now();
        Document document = new Document();
        document.setOrganizationId(organizationId);
        document.setBranchId(authorizationService.currentUser().branch().orElse(null));
        document.setPatientId(request.patientId());
        document.setDocumentTypeId(request.documentTypeId());
        document.setEntityType(request.entityType());
        document.setEntityId(request.entityId());
        document.setTitle(request.title());
        document.setFileName(request.fileName());
        document.setMimeType(request.mimeType());
        document.setFileSize((long) content.length);
        document.setStorageProvider(storage.providerName());
        document.setStorageKey(storageKey);
        document.setStatus(STATUS_ACTIVE);
        document.setVisibility(normalizeVisibility(request.visibility()));
        document.setCreatedBy(authorizationService.currentUserId());
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        Document saved = documentRepository.save(document);

        DocumentVersion version = newVersion(saved.getId(), 1, request.fileName(), request.mimeType(),
                (long) content.length, storageKey, checksum(content), now);
        DocumentVersion savedVersion = versionRepository.save(version);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DOCUMENT_CREATED", ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId())
                .withSnapshot(null, java.util.Map.of("fileName", request.fileName(),
                        "version", savedVersion.getVersionNumber())));

        return DocumentMapper.toResponse(saved, savedVersion);
    }

    @Transactional
    public DocumentResponse addVersion(UUID documentId, DocumentVersionRequest request) {
        authorizationService.requirePermission(PERMISSION_UPLOAD);
        UUID organizationId = authorizationService.requireOrganizationId();
        Document document = documentRepository.findForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found"));
        requireBranch(document);
        if (!STATUS_ACTIVE.equals(document.getStatus())) {
            throw new BusinessValidationException("DOCUMENT_ARCHIVED", "Archived documents cannot be changed");
        }
        byte[] content = decode(request.contentBase64());

        String storageKey = keyFactory.newKey(organizationId, request.fileName());
        storage.store(storageKey, content);

        int nextVersion = versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId)
                .map(existing -> existing.getVersionNumber() + 1)
                .orElse(1);
        Instant now = Instant.now();
        DocumentVersion version = newVersion(documentId, nextVersion, request.fileName(), request.mimeType(),
                (long) content.length, storageKey, checksum(content), now);
        DocumentVersion savedVersion = versionRepository.save(version);

        document.setFileName(request.fileName());
        document.setMimeType(request.mimeType());
        document.setFileSize((long) content.length);
        document.setStorageKey(storageKey);
        document.setStorageProvider(storage.providerName());
        document.setUpdatedAt(now);
        documentRepository.save(document);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DOCUMENT_VERSION_ADDED", ENTITY_TYPE, documentId)
                .withPatient(document.getPatientId())
                .withSnapshot(null, java.util.Map.of("version", nextVersion, "fileName", request.fileName())));

        return DocumentMapper.toResponse(document, savedVersion);
    }

    @Transactional
    public DocumentResponse get(UUID documentId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        DocumentVersion current = currentVersion(documentId);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DOCUMENT_VIEWED", ENTITY_TYPE, documentId)
                .withPatient(document.getPatientId()));
        return DocumentMapper.toResponse(document, current);
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentResponse> list(int page, int size) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        return PageResponse.from(
                documentRepository.findAccessible(organizationId, authorizationService.currentUser().branch().orElse(null), PageRequests.of(page, size)),
                document -> DocumentMapper.toResponse(document, currentVersion(document.getId())));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listForPatient(UUID patientId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        return documentRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(patientId, organizationId)
                .stream()
                .filter(this::accessibleBranch)
                .map(document -> DocumentMapper.toResponse(document, currentVersion(document.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listForEntity(String entityType, UUID entityId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        return documentRepository.findByEntityTypeAndEntityIdAndOrganizationIdOrderByCreatedAtDesc(entityType, entityId, organizationId).stream()
                .filter(this::accessibleBranch)
                .map(document -> DocumentMapper.toResponse(document, currentVersion(document.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentVersionResponse> listVersions(UUID documentId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        return versionRepository.findByDocumentIdOrderByVersionNumberAsc(document.getId()).stream()
                .map(DocumentMapper::toVersionResponse)
                .toList();
    }

    @Transactional
    public DocumentResponse archive(UUID documentId) {
        authorizationService.requirePermission(PERMISSION_DELETE);
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        document.setStatus(STATUS_ARCHIVED);
        document.setUpdatedAt(Instant.now());
        documentRepository.save(document);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DOCUMENT_ARCHIVED", ENTITY_TYPE, documentId)
                .withPatient(document.getPatientId()));
        return DocumentMapper.toResponse(document, currentVersion(documentId));
    }

    /**
     * Issues a short-lived, signed access grant for the document's current version (§58).
     */
    @Transactional
    public DocumentDownloadResponse issueDownload(UUID documentId) {
        authorizationService.requirePermission(PERMISSION_DOWNLOAD);
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        requireActive(document);
        DocumentVersion current = currentVersion(documentId);
        DocumentAccessTokenService.IssuedToken issued = tokenService.issue(documentId);
        String downloadUrl = "/api/v1/documents/" + documentId + "/content?token=" + issued.token();
        return new DocumentDownloadResponse(documentId,
                current != null ? current.getVersionNumber() : null,
                current != null ? current.getFileName() : document.getFileName(),
                current != null ? current.getMimeType() : document.getMimeType(),
                current != null ? current.getFileSize() : document.getFileSize(),
                current != null ? current.getChecksum() : null,
                downloadUrl, issued.expiresAt());
    }

    /**
     * Verifies the signed grant and returns the file content plus metadata.
     * Works in two modes:
     * - With JWT context: validates permission + org/branch access
     * - Token-only (no JWT): validates token + document exists and is active
     */
    @Transactional
    public DownloadContent download(UUID documentId, String token) {
        UUID tokenDocumentId = tokenService.verify(token);
        if (!documentId.equals(tokenDocumentId)) {
            throw new com.hms.common.exception.UnauthorizedException(
                    "DOCUMENT_ACCESS_DENIED", "Document access token does not match the requested document");
        }
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found"));
        if (!STATUS_ACTIVE.equals(document.getStatus())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found");
        }
        // If JWT context exists, enforce permission and org/branch match
        if (authorizationService.hasAuthentication()) {
            authorizationService.requirePermission(PERMISSION_DOWNLOAD);
            requireDocument(documentId, authorizationService.requireOrganizationId());
        }
        DocumentVersion current = currentVersion(documentId);
        if (current == null) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document has no stored version");
        }
        byte[] content = storage.retrieve(current.getStorageKey());
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DOCUMENT_DOWNLOADED", ENTITY_TYPE, documentId)
                .withPatient(document.getPatientId()));
        return new DownloadContent(current.getFileName(), current.getMimeType(), content);
    }

    private Document requireDocument(UUID documentId, UUID organizationId) {
        Document document = documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found"));
        requireBranch(document);
        return document;
    }

    private boolean accessibleBranch(Document document) {
        return document.getBranchId() == null
                || authorizationService.currentUser().branch().filter(document.getBranchId()::equals).isPresent();
    }

    private void requireBranch(Document document) {
        if (!accessibleBranch(document)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found");
        }
    }

    private void requireActive(Document document) {
        if (!STATUS_ACTIVE.equals(document.getStatus())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found");
        }
    }

    private void requireDocumentType(UUID documentTypeId, UUID organizationId) {
        documentTypeRepository.findByIdAndOrganizationId(documentTypeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("DOCUMENT_TYPE_NOT_FOUND", "Document type not found"));
    }

    private DocumentVersion currentVersion(UUID documentId) {
        return versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId).orElse(null);
    }

    private DocumentVersion newVersion(UUID documentId, int versionNumber, String fileName, String mimeType,
                                       Long fileSize, String storageKey, String checksum, Instant now) {
        DocumentVersion version = new DocumentVersion();
        version.setDocumentId(documentId);
        version.setVersionNumber(versionNumber);
        version.setFileName(fileName);
        version.setMimeType(mimeType);
        version.setFileSize(fileSize);
        version.setStorageKey(storageKey);
        version.setChecksum(checksum);
        version.setCreatedBy(authorizationService.currentUserId());
        version.setCreatedAt(now);
        return version;
    }

    private static String normalizeVisibility(String visibility) {
        if (visibility == null || visibility.isBlank()) {
            return DEFAULT_VISIBILITY;
        }
        String normalized = visibility.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (normalized) {
            case "PRIVATE", "PATIENT", "INTERNAL" -> normalized;
            default -> DEFAULT_VISIBILITY;
        };
    }

    private static byte[] decode(String contentBase64) {
        if (contentBase64 == null || contentBase64.isBlank()) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "Document content is required");
        }
        try {
            return Base64.getDecoder().decode(contentBase64);
        } catch (IllegalArgumentException exception) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "Document content is not valid base64");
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
        } catch (NoSuchAlgorithmException exception) {
            return null;
        }
    }

    /** Downloaded file content and its metadata. */
    public record DownloadContent(String fileName, String mimeType, byte[] content) {

        public String contentAsText() {
            return new String(content, StandardCharsets.UTF_8);
        }
    }
}
