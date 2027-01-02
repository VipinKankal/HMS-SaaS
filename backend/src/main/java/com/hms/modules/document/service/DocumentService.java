package com.hms.modules.document.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.UnauthorizedException;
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
import com.hms.modules.patient.entity.Patient;
import com.hms.common.idempotency.IdempotencyService;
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
    private static final String PATIENT_VIEW = "PATIENT_VIEW";
    private static final String PATIENT_CREATE = "PATIENT_CREATE";
    private static final String PATIENT_ID_PROOF = "PATIENT_ID_PROOF";
    private static final String LAB_REPORT = "LAB_REPORT";

    private static final String AUDIT_MODULE = "DOCUMENT";
    private static final String ENTITY_TYPE = "Document";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_ARCHIVED = "ARCHIVED";
    private static final String DEFAULT_VISIBILITY = "PRIVATE";
    private static final String NOT_FOUND_CODE = "DOCUMENT_NOT_FOUND";
    private static final String CONTENT_INVALID_CODE = "DOCUMENT_CONTENT_INVALID";
    private static final long MAX_PATIENT_ID_PROOF_SIZE = 5L * 1024 * 1024;
    private static final String PATIENT_NOT_FOUND_CODE = "PATIENT_NOT_FOUND";

    private final DocumentRepository documentRepository;
    private final DocumentVersionRepository versionRepository;
    private final DocumentTypeRepository documentTypeRepository;
    private final DocumentStorage storage;
    private final StorageKeyFactory keyFactory;
    private final DocumentAccessTokenService tokenService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final com.hms.modules.patient.repository.PatientRepository patientRepository;
    private final IdempotencyService idempotencyService;

    public DocumentService(DocumentRepository documentRepository,
                           DocumentVersionRepository versionRepository,
                           DocumentTypeRepository documentTypeRepository,
                           DocumentStorage storage,
                           StorageKeyFactory keyFactory,
                           DocumentAccessTokenService tokenService,
                           AuthorizationService authorizationService,
                           AuditService auditService,
                           com.hms.modules.patient.repository.PatientRepository patientRepository,
                           IdempotencyService idempotencyService) {
        this.documentRepository = documentRepository;
        this.versionRepository = versionRepository;
        this.documentTypeRepository = documentTypeRepository;
        this.storage = storage;
        this.keyFactory = keyFactory;
        this.tokenService = tokenService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.patientRepository = patientRepository;
        this.idempotencyService = idempotencyService;
    }

    @Transactional
    public DocumentResponse create(DocumentCreateRequest request) {
        authorizationService.requirePermission(PERMISSION_UPLOAD);
        UUID organizationId = authorizationService.requireOrganizationId();
        if (isPatientIdProofType(request.entityType())) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE,
                    "Patient ID proof documents must use the patient document endpoint");
        }
        byte[] content = decode(request.contentBase64());
        if (request.documentTypeId() != null) {
            requireDocumentType(request.documentTypeId(), organizationId);
        }
        return saveDocument(request.patientId(), request.documentTypeId(), request.entityType(),
                request.entityId(), request.title(), request.fileName(), request.mimeType(),
                request.visibility(), content, organizationId,
                authorizationService.currentUser().branch().orElse(null));
    }

    @Transactional
    public UUID createLabReportDocument(UUID patientId, UUID reportId, String reportNumber, byte[] pdf) {
        authorizationService.requirePermission("LAB_RESULT_FINALIZE");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found"));
        if (pdf == null || pdf.length < 5
                || pdf[0] != '%' || pdf[1] != 'P' || pdf[2] != 'D' || pdf[3] != 'F' || pdf[4] != '-') {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "Generated lab report is not a PDF");
        }
        DocumentResponse response = saveDocument(patientId, null, LAB_REPORT, reportId,
                "Laboratory report " + reportNumber, reportNumber + ".pdf", "application/pdf",
                DEFAULT_VISIBILITY, pdf, organizationId, branchId);
        return response.id();
    }

    private DocumentResponse saveDocument(UUID patientId, UUID documentTypeId, String entityType,
                                          UUID entityId, String title, String fileName, String mimeType,
                                          String visibility, byte[] content, UUID organizationId, UUID branchId) {
        if (patientId != null) {
            patientRepository.findById(patientId)
                    .filter(patient -> organizationId.equals(patient.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found"));
        }
        String storageKey = keyFactory.newKey(organizationId, fileName);
        storage.store(storageKey, content);

        Instant now = Instant.now();
        Document document = new Document();
        document.setOrganizationId(organizationId);
        document.setBranchId(branchId);
        document.setPatientId(patientId);
        document.setDocumentTypeId(documentTypeId);
        document.setEntityType(entityType);
        document.setEntityId(entityId);
        document.setTitle(title);
        document.setFileName(fileName);
        document.setMimeType(mimeType);
        document.setFileSize((long) content.length);
        document.setStorageProvider(storage.providerName());
        document.setStorageKey(storageKey);
        document.setStatus(STATUS_ACTIVE);
        document.setVisibility(normalizeVisibility(visibility));
        document.setCreatedBy(authorizationService.currentUserId());
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        Document saved = documentRepository.save(document);

        DocumentVersion version = newVersion(saved.getId(), 1, fileName, mimeType,
                (long) content.length, storageKey, checksum(content), now);
        DocumentVersion savedVersion = versionRepository.save(version);

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "DOCUMENT_CREATED", ENTITY_TYPE, saved.getId())
                .withPatient(saved.getPatientId())
                .withSnapshot(null, java.util.Map.of("fileName", fileName,
                        "version", savedVersion.getVersionNumber())));

        return DocumentMapper.toResponse(saved, savedVersion);
    }

    @Transactional
    public DocumentResponse createPatientIdProof(UUID patientId, String documentType, MultipartFile file) {
        authorizationService.requirePermission(PATIENT_CREATE);
        Patient patient = requireScopedPatient(patientId);
        ValidatedPatientIdProof proof = validatePatientIdProof(documentType, file);
        UUID organizationId = patient.getOrganizationId();
        String storageKey = keyFactory.newKey(organizationId, proof.fileName());
        storage.store(storageKey, proof.content());

        Instant now = Instant.now();
        Document document = new Document();
        document.setOrganizationId(organizationId);
        document.setBranchId(patient.getBranchId());
        document.setPatientId(patient.getId());
        document.setEntityType(PATIENT_ID_PROOF);
        document.setEntityId(patient.getId());
        document.setTitle("Patient ID proof - " + proof.documentType());
        document.setFileName(proof.fileName());
        document.setMimeType(proof.mimeType());
        document.setFileSize((long) proof.content().length);
        document.setStorageProvider(storage.providerName());
        document.setStorageKey(storageKey);
        document.setStatus(STATUS_ACTIVE);
        document.setVisibility(DEFAULT_VISIBILITY);
        document.setCreatedBy(authorizationService.currentUserId());
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        Document saved = documentRepository.save(document);

        DocumentVersion savedVersion = versionRepository.save(newVersion(saved.getId(), 1,
                proof.fileName(), proof.mimeType(), (long) proof.content().length,
                storageKey, checksum(proof.content()), now));
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_ID_PROOF_UPLOADED", ENTITY_TYPE, saved.getId())
                .withPatient(patient.getId())
                .withSnapshot(null, java.util.Map.of("documentType", proof.documentType(), "version", 1)));
        return DocumentMapper.toResponse(saved, savedVersion);
    }

    @Transactional
    public DocumentResponse createPatientIdProof(
            UUID patientId, String documentType, MultipartFile file, String idempotencyKey) {
        if (idempotencyKey == null || file == null) {
            return createPatientIdProof(patientId, documentType, file);
        }
        authorizationService.requirePermission(PATIENT_CREATE);
        String contentHash;
        try {
            contentHash = checksum(file.getBytes());
        } catch (IOException exception) {
            throw new ExternalServiceException("DOCUMENT_CONTENT_READ_FAILED",
                    "Uploaded document could not be read", exception);
        }
        var fingerprint = new PatientIdProofFingerprint(
                patientId, Objects.toString(documentType, ""),
                Objects.toString(file.getOriginalFilename(), ""), contentHash);
        return idempotencyService.executeWithAuthorization(
                idempotencyKey, "PATIENT_ID_PROOF_UPLOAD:" + patientId, fingerprint,
                DocumentResponse.class,
                () -> authorizationService.requirePermission(PATIENT_CREATE),
                () -> createPatientIdProof(patientId, documentType, file));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listPatientIdProofs(UUID patientId) {
        authorizationService.requirePermission(PATIENT_VIEW);
        Patient patient = requireScopedPatient(patientId);
        return documentRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(
                        patient.getId(), patient.getOrganizationId()).stream()
                .filter(document -> isPatientIdProof(document)
                        && Objects.equals(document.getBranchId(), patient.getBranchId())
                        && STATUS_ACTIVE.equals(document.getStatus()))
                .map(document -> DocumentMapper.toResponse(document, currentVersion(document.getId())))
                .toList();
    }

    @Transactional
    public DownloadContent viewPatientIdProof(UUID patientId, UUID documentId) {
        authorizationService.requirePermission(PATIENT_VIEW);
        Patient patient = requireScopedPatient(patientId);
        Document document = requirePatientIdProof(patient, documentId);
        requireActive(document);
        DocumentVersion current = currentVersion(documentId);
        if (current == null) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found");
        }
        byte[] content = storage.retrieve(current.getStorageKey());
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_ID_PROOF_VIEWED", ENTITY_TYPE, documentId)
                .withPatient(patient.getId()));
        return new DownloadContent(current.getFileName(), current.getMimeType(), content);
    }

    @Transactional
    public void deletePatientIdProof(UUID patientId, UUID documentId) {
        authorizationService.requirePermission(PATIENT_CREATE);
        Patient patient = requireScopedPatient(patientId);
        Document document = requirePatientIdProof(patient, documentId);
        List<DocumentVersion> versions = versionRepository.findByDocumentIdOrderByVersionNumberAsc(documentId);
        Set<String> storageKeys = versions.stream()
                .map(version -> version.getStorageKey())
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        if (storageKeys.isEmpty() && document.getStorageKey() != null) {
            storageKeys = Set.of(document.getStorageKey());
        }
        for (String storageKey : storageKeys) {
            storage.delete(storageKey);
        }
        versionRepository.deleteAll(versions);
        documentRepository.delete(document);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_ID_PROOF_DELETED", ENTITY_TYPE, documentId)
                .withPatient(patient.getId()));
    }

    @Transactional
    public DocumentResponse addVersion(UUID documentId, DocumentVersionRequest request) {
        authorizationService.requirePermission(PERMISSION_UPLOAD);
        UUID organizationId = authorizationService.requireOrganizationId();
        Document document = documentRepository.findForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found"));
        requireBranch(document);
        requireNotPatientIdProof(document);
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
        requireNotPatientIdProof(document);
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
                documentRepository.findAccessibleExcludingPatientIdProof(
                        organizationId, authorizationService.currentUser().branch().orElse(null), PageRequests.of(page, size)),
                document -> DocumentMapper.toResponse(document, currentVersion(document.getId())));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listForPatient(UUID patientId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        return documentRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(patientId, organizationId)
                .stream()
                .filter(document -> accessibleBranch(document) && !isPatientIdProof(document))
                .map(document -> DocumentMapper.toResponse(document, currentVersion(document.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listForEntity(String entityType, UUID entityId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        return documentRepository.findByEntityTypeAndEntityIdAndOrganizationIdOrderByCreatedAtDesc(entityType, entityId, organizationId).stream()
                .filter(document -> accessibleBranch(document) && !isPatientIdProof(document))
                .map(document -> DocumentMapper.toResponse(document, currentVersion(document.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentVersionResponse> listVersions(UUID documentId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        requireNotPatientIdProof(document);
        return versionRepository.findByDocumentIdOrderByVersionNumberAsc(document.getId()).stream()
                .map(DocumentMapper::toVersionResponse)
                .toList();
    }

    @Transactional
    public DocumentResponse archive(UUID documentId) {
        authorizationService.requirePermission(PERMISSION_DELETE);
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        requireNotPatientIdProof(document);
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
        Document document = requireDocument(documentId, authorizationService.requireOrganizationId());
        if (isLabReport(document)) {
            authorizationService.requireAnyPermission("LAB_RESULT_VIEW", "LAB_REPORT_PRINT");
        } else {
            authorizationService.requirePermission(PERMISSION_DOWNLOAD);
        }
        requireNotPatientIdProof(document);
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
        if (isPatientIdProof(document)) {
            throw new UnauthorizedException("DOCUMENT_ACCESS_DENIED",
                    "Patient ID proof documents require patient-scoped access");
        }
        if (!STATUS_ACTIVE.equals(document.getStatus())) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found");
        }
        // If JWT context exists, enforce permission and org/branch match
        if (authorizationService.hasAuthentication()) {
            Document scopedDocument = requireDocument(documentId, authorizationService.requireOrganizationId());
            if (isLabReport(scopedDocument)) {
                authorizationService.requireAnyPermission("LAB_RESULT_VIEW", "LAB_REPORT_PRINT");
            } else {
                authorizationService.requirePermission(PERMISSION_DOWNLOAD);
            }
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

    private Patient requireScopedPatient(UUID patientId) {
        UUID organizationId = authorizationService.requireOrganizationId();
        boolean broadBranchScope = authorizationService.hasRole("HOSPITAL_OWNER")
                || authorizationService.hasRole("SUPER_ADMIN");
        var patient = broadBranchScope
                ? patientRepository.findByIdAndOrganizationId(patientId, organizationId)
                : patientRepository.findByIdAndOrganizationIdAndBranchId(
                        patientId, organizationId, authorizationService.requireBranchId());
        return patient.orElseThrow(() ->
                new ResourceNotFoundException(PATIENT_NOT_FOUND_CODE, "Patient not found"));
    }

    private Document requirePatientIdProof(Patient patient, UUID documentId) {
        return documentRepository.findByIdAndOrganizationId(documentId, patient.getOrganizationId())
                .filter(document -> patient.getId().equals(document.getPatientId())
                        && Objects.equals(patient.getBranchId(), document.getBranchId())
                        && isPatientIdProof(document))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found"));
    }

    private static void requireNotPatientIdProof(Document document) {
        if (isPatientIdProof(document)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Document not found");
        }
    }

    private static boolean isPatientIdProof(Document document) {
        return isPatientIdProofType(document.getEntityType());
    }

    private static boolean isLabReport(Document document) {
        return LAB_REPORT.equalsIgnoreCase(Objects.toString(document.getEntityType(), ""));
    }

    private static boolean isPatientIdProofType(String entityType) {
        return entityType != null && PATIENT_ID_PROOF.equalsIgnoreCase(entityType);
    }

    private static ValidatedPatientIdProof validatePatientIdProof(String documentType, MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() <= 0) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "Document content is required");
        }
        if (file.getSize() > MAX_PATIENT_ID_PROOF_SIZE) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "Each document must be 5 MB or smaller");
        }
        String fileName = safeFileName(file.getOriginalFilename());
        String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String expectedMimeType = switch (extension) {
            case "pdf" -> "application/pdf";
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            default -> throw new BusinessValidationException(CONTENT_INVALID_CODE,
                    "Only PDF, JPEG, and PNG documents are allowed");
        };
        String mimeType = file.getContentType();
        if (mimeType == null || !expectedMimeType.equalsIgnoreCase(mimeType)) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE,
                    "Document type and file extension do not match");
        }
        String normalizedType = normalizeIdProofType(documentType);
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new ExternalServiceException("DOCUMENT_CONTENT_READ_FAILED",
                    "Uploaded document could not be read", exception);
        }
        if (content.length == 0 || content.length > MAX_PATIENT_ID_PROOF_SIZE
                || !hasExpectedSignature(content, expectedMimeType)) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE,
                    "Uploaded document content is invalid");
        }
        return new ValidatedPatientIdProof(normalizedType, fileName, expectedMimeType, content);
    }

    private static String safeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "A document file name is required");
        }
        String baseName = originalFileName.replace('\\', '/');
        baseName = baseName.substring(baseName.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_");
        if (baseName.isBlank() || baseName.length() > 500) {
            throw new BusinessValidationException(CONTENT_INVALID_CODE, "Document file name is invalid");
        }
        return baseName;
    }

    private static String normalizeIdProofType(String documentType) {
        if (documentType == null || documentType.isBlank()) {
            return "Unspecified ID proof";
        }
        return switch (documentType.trim().toLowerCase(Locale.ROOT)) {
            case "aadhaar card" -> "Aadhaar Card";
            case "pan card" -> "PAN Card";
            case "voter id" -> "Voter ID";
            case "driving licence" -> "Driving Licence";
            case "passport" -> "Passport";
            case "other government id" -> "Other Government ID";
            default -> throw new BusinessValidationException(CONTENT_INVALID_CODE,
                    "ID proof type is not supported");
        };
    }

    private static boolean hasExpectedSignature(byte[] content, String mimeType) {
        return switch (mimeType) {
            case "application/pdf" -> content.length >= 5
                    && content[0] == '%' && content[1] == 'P' && content[2] == 'D'
                    && content[3] == 'F' && content[4] == '-';
            case "image/jpeg" -> content.length >= 3
                    && (content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8
                    && (content[2] & 0xFF) == 0xFF;
            case "image/png" -> content.length >= 8
                    && (content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N'
                    && content[3] == 'G' && (content[4] & 0xFF) == 0x0D
                    && (content[5] & 0xFF) == 0x0A && (content[6] & 0xFF) == 0x1A
                    && (content[7] & 0xFF) == 0x0A;
            default -> false;
        };
    }

    private record ValidatedPatientIdProof(String documentType, String fileName, String mimeType,
                                           byte[] content) {
    }

    private record PatientIdProofFingerprint(UUID patientId, String documentType, String fileName, String checksum) {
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
