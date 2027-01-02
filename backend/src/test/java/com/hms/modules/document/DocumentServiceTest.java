package com.hms.modules.document;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.document.config.DocumentProperties;
import com.hms.modules.document.dto.request.DocumentCreateRequest;
import com.hms.modules.document.dto.request.DocumentVersionRequest;
import com.hms.modules.document.dto.response.DocumentDownloadResponse;
import com.hms.modules.document.dto.response.DocumentResponse;
import com.hms.modules.document.entity.Document;
import com.hms.modules.document.entity.DocumentVersion;
import com.hms.modules.document.repository.DocumentRepository;
import com.hms.modules.document.repository.DocumentTypeRepository;
import com.hms.modules.document.repository.DocumentVersionRepository;
import com.hms.modules.document.service.DocumentAccessTokenService;
import com.hms.modules.document.service.DocumentService;
import com.hms.modules.document.util.StorageKeyFactory;
@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock private DocumentRepository documentRepository;
    @Mock private DocumentVersionRepository versionRepository;
    @Mock private DocumentTypeRepository documentTypeRepository;
    @Mock private DocumentStorage storage;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;
    @Mock private com.hms.modules.patient.repository.PatientRepository patientRepository;
    @Mock private com.hms.common.idempotency.IdempotencyService idempotencyService;

    private DocumentAccessTokenService tokenService;
    private DocumentService service;

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID patientId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        DocumentProperties properties = new DocumentProperties();
        properties.setAccessSecret("unit-test-secret-value-0123456789");
        properties.setAccessTokenTtlSeconds(60);
        tokenService = new DocumentAccessTokenService(properties);
        service = new DocumentService(documentRepository, versionRepository, documentTypeRepository,
                storage, new StorageKeyFactory(), tokenService, authorizationService, auditService,
                patientRepository, idempotencyService);
    }

    private AuthenticatedUser user() {
        return new AuthenticatedUser(userId, organizationId, branchId, Set.of(), Set.of(), 1L);
    }

    private void stubIdentity() {
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.requireBranchId()).thenReturn(branchId);
        lenient().when(authorizationService.currentUser()).thenReturn(user());
        lenient().when(authorizationService.currentUserId()).thenReturn(userId);
        lenient().when(storage.providerName()).thenReturn("local");
    }

    private com.hms.modules.patient.entity.Patient scopedPatient() {
        var patient = new com.hms.modules.patient.entity.Patient();
        patient.setId(patientId);
        patient.setOrganizationId(organizationId);
        patient.setBranchId(branchId);
        return patient;
    }

    private void stubScopedPatient() {
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.of(scopedPatient()));
    }

    private MockMultipartFile validPdf(String fieldName, String name) {
        return new MockMultipartFile(fieldName, name, "application/pdf",
                "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    void entityListingUsesOrganizationScopeAndExcludesOtherBranches() {
        stubIdentity();
        UUID entityId = UUID.randomUUID();
        Document own = new Document();
        own.setId(UUID.randomUUID());
        own.setBranchId(branchId);
        Document foreign = new Document();
        foreign.setId(UUID.randomUUID());
        foreign.setBranchId(UUID.randomUUID());
        when(documentRepository.findByEntityTypeAndEntityIdAndOrganizationIdOrderByCreatedAtDesc(
                "LabReport", entityId, organizationId)).thenReturn(java.util.List.of(own, foreign));
        assertThat(service.listForEntity("LabReport", entityId)).hasSize(1);
        verify(documentRepository, never()).findByEntityTypeAndEntityIdOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void getHidesDocumentFromAnotherBranch() {
        stubIdentity();
        UUID id = UUID.randomUUID();
        Document document = new Document();
        document.setId(id);
        document.setBranchId(UUID.randomUUID());
        when(documentRepository.findByIdAndOrganizationId(id, organizationId)).thenReturn(Optional.of(document));
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class);
        verify(versionRepository, never()).findFirstByDocumentIdOrderByVersionNumberDesc(any());
    }

    @Test
    void createStoresContentGeneratesKeyAndAudits() {
        stubIdentity();
        var patient = org.springframework.beans.BeanUtils.instantiateClass(com.hms.modules.patient.entity.Patient.class);
        patient.setOrganizationId(organizationId);
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.save(any(DocumentVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String content = Base64.getEncoder().encodeToString("hello".getBytes(StandardCharsets.UTF_8));
        DocumentResponse response = service.create(new DocumentCreateRequest(
                patientId, null, "LabReport", UUID.randomUUID(), "Title", "report.txt",
                "text/plain", null, content));

        assertThat(response.fileName()).isEqualTo("report.txt");
        assertThat(response.fileSize()).isEqualTo(5L);
        assertThat(response.currentVersion()).isEqualTo(1);
        assertThat(response.storageProvider()).isEqualTo("local");
        assertThat(response.visibility()).isEqualTo("PRIVATE");
        assertThat(response.checksum()).hasSize(64);
        verify(storage).store(any(String.class), any(byte[].class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void generatedLabReportDocumentIsPersistedWithinTheCurrentBranch() {
        stubIdentity();
        stubScopedPatient();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(scopedPatient()));
        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> {
            Document document = invocation.getArgument(0);
            document.setId(UUID.randomUUID());
            return document;
        });
        when(versionRepository.save(any(DocumentVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        UUID reportId = UUID.randomUUID();

        UUID documentId = service.createLabReportDocument(
                patientId, reportId, "RPT-000001", "%PDF-1.7\nreport".getBytes(StandardCharsets.US_ASCII));

        assertThat(documentId).isNotNull();
        var saved = org.mockito.ArgumentCaptor.forClass(Document.class);
        verify(documentRepository).save(saved.capture());
        assertThat(saved.getValue().getOrganizationId()).isEqualTo(organizationId);
        assertThat(saved.getValue().getBranchId()).isEqualTo(branchId);
        assertThat(saved.getValue().getPatientId()).isEqualTo(patientId);
        assertThat(saved.getValue().getEntityType()).isEqualTo("LAB_REPORT");
        assertThat(saved.getValue().getEntityId()).isEqualTo(reportId);
        assertThat(saved.getValue().getMimeType()).isEqualTo("application/pdf");
        verify(authorizationService).requirePermission("LAB_RESULT_FINALIZE");
    }

    @Test
    void labReportDownloadUsesLabResultViewPermissionInsteadOfGenericDocumentDownload() {
        stubIdentity();
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setBranchId(branchId);
        document.setEntityType("LAB_REPORT");
        document.setStatus("ACTIVE");
        document.setFileName("RPT-000001.pdf");
        document.setMimeType("application/pdf");
        DocumentVersion version = new DocumentVersion();
        version.setVersionNumber(1);
        version.setFileName(document.getFileName());
        version.setMimeType(document.getMimeType());
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.of(document));
        when(versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId))
                .thenReturn(Optional.of(version));

        service.issueDownload(documentId);

        verify(authorizationService).requireAnyPermission("LAB_RESULT_VIEW", "LAB_REPORT_PRINT");
        verify(authorizationService, never()).requirePermission("DOCUMENT_DOWNLOAD");
    }

    @Test
    void authorizedPrintPermissionCanDownloadLabReportsWithoutResultViewPermission() {
        stubIdentity();
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setBranchId(branchId);
        document.setEntityType("LAB_REPORT");
        document.setStatus("ACTIVE");
        document.setFileName("RPT-000001.pdf");
        document.setMimeType("application/pdf");
        DocumentVersion version = new DocumentVersion();
        version.setVersionNumber(1);
        version.setFileName(document.getFileName());
        version.setMimeType(document.getMimeType());
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.of(document));
        when(versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId))
                .thenReturn(Optional.of(version));

        service.issueDownload(documentId);

        verify(authorizationService).requireAnyPermission("LAB_RESULT_VIEW", "LAB_REPORT_PRINT");
        verify(authorizationService, never()).requirePermission("LAB_RESULT_VIEW");
    }

    @Test
    void createRejectsForeignPatientBeforeWritingFile() {
        stubIdentity();
        var patient = org.springframework.beans.BeanUtils.instantiateClass(com.hms.modules.patient.entity.Patient.class);
        patient.setOrganizationId(UUID.randomUUID());
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(patient));
        assertThatThrownBy(() -> service.create(new DocumentCreateRequest(patientId, null, null, null,
                "Title", "report.txt", "text/plain", "PATIENT", "aGVsbG8=")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(storage, never()).store(any(), any());
    }

    @Test
    void createRejectsInvalidBase64() {
        stubIdentity();
        assertThatThrownBy(() -> service.create(new DocumentCreateRequest(
                null, null, null, null, null, "file.txt", null, null, "!!not-base64!!")))
                .isInstanceOf(BusinessValidationException.class);
        verify(storage, never()).store(any(), any());
    }

    @Test
    void patientIdProofUploadStoresMultipleFilesWithTenantBranchAndUploaderMetadata() {
        stubIdentity();
        stubScopedPatient();
        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> {
            Document document = invocation.getArgument(0);
            document.setId(UUID.randomUUID());
            return document;
        });
        when(versionRepository.save(any(DocumentVersion.class))).thenAnswer(invocation -> {
            DocumentVersion version = invocation.getArgument(0);
            version.setId(UUID.randomUUID());
            return version;
        });

        DocumentResponse first = service.createPatientIdProof(patientId, "Aadhaar Card",
                validPdf("file", "../../front-id.pdf"));
        DocumentResponse second = service.createPatientIdProof(patientId, "Aadhaar Card",
                validPdf("file", "back-id.pdf"));

        assertThat(first.id()).isNotNull();
        assertThat(first.patientId()).isEqualTo(patientId);
        assertThat(first.entityType()).isEqualTo("PATIENT_ID_PROOF");
        assertThat(first.fileName()).isEqualTo("front-id.pdf");
        assertThat(second.id()).isNotEqualTo(first.id());
        org.mockito.ArgumentCaptor<Document> documentCaptor =
                org.mockito.ArgumentCaptor.forClass(Document.class);
        verify(documentRepository, org.mockito.Mockito.times(2)).save(documentCaptor.capture());
        assertThat(documentCaptor.getAllValues()).allSatisfy(document -> {
            assertThat(document.getOrganizationId()).isEqualTo(organizationId);
            assertThat(document.getBranchId()).isEqualTo(branchId);
            assertThat(document.getCreatedBy()).isEqualTo(userId);
            assertThat(document.getStorageKey()).doesNotContain("..");
        });
        verify(storage, org.mockito.Mockito.times(2)).store(any(), any());
    }

    @Test
    void patientIdProofRejectsMimeMismatchAndOversizedFiles() {
        stubIdentity();
        stubScopedPatient();
        MockMultipartFile wrongMime = new MockMultipartFile("file", "proof.pdf", "image/png",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        MockMultipartFile tooLarge = new MockMultipartFile("file", "proof.pdf", "application/pdf",
                new byte[5 * 1024 * 1024 + 1]);

        assertThatThrownBy(() -> service.createPatientIdProof(patientId, "PAN Card", wrongMime))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("extension do not match");
        assertThatThrownBy(() -> service.createPatientIdProof(patientId, "PAN Card", tooLarge))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("5 MB");
        verify(storage, never()).store(any(), any());
    }

    @Test
    void patientIdProofRejectsInvalidFileSignature() {
        stubIdentity();
        stubScopedPatient();
        MockMultipartFile invalidPdf = new MockMultipartFile("file", "proof.pdf", "application/pdf",
                "not a pdf".getBytes(StandardCharsets.US_ASCII));

        assertThatThrownBy(() -> service.createPatientIdProof(patientId, "PAN Card", invalidPdf))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("content is invalid");
        verify(storage, never()).store(any(), any());
    }

    @Test
    void patientIdProofAcceptsJpegAndPngSignatures() {
        stubIdentity();
        stubScopedPatient();
        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> {
            Document document = invocation.getArgument(0);
            document.setId(UUID.randomUUID());
            return document;
        });
        when(versionRepository.save(any(DocumentVersion.class))).thenAnswer(invocation -> {
            DocumentVersion version = invocation.getArgument(0);
            version.setId(UUID.randomUUID());
            return version;
        });
        MockMultipartFile jpeg = new MockMultipartFile("file", "front.jpg", "image/jpeg",
                new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
        MockMultipartFile png = new MockMultipartFile("file", "back.png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});

        assertThat(service.createPatientIdProof(patientId, "Aadhaar Card", jpeg).mimeType())
                .isEqualTo("image/jpeg");
        assertThat(service.createPatientIdProof(patientId, "Aadhaar Card", png).mimeType())
                .isEqualTo("image/png");
        verify(storage, org.mockito.Mockito.times(2)).store(any(), any());
    }

    @Test
    void patientIdProofUploadRequiresPatientCreatePermission() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "denied"))
                .when(authorizationService).requirePermission("PATIENT_CREATE");

        assertThatThrownBy(() -> service.createPatientIdProof(patientId, "PAN Card",
                validPdf("file", "proof.pdf")))
                .isInstanceOf(AuthorizationException.class);
        verify(patientRepository, never()).findByIdAndOrganizationIdAndBranchId(any(), any(), any());
        verify(storage, never()).store(any(), any());
    }

    @Test
    void patientIdProofAccessDoesNotResolvePatientsOutsideTheCurrentTenantBranch() {
        stubIdentity();
        when(patientRepository.findByIdAndOrganizationIdAndBranchId(patientId, organizationId, branchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listPatientIdProofs(patientId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Patient not found");
        verify(documentRepository, never()).findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void patientIdProofListingRequiresPatientViewPermission() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "denied"))
                .when(authorizationService).requirePermission("PATIENT_VIEW");

        assertThatThrownBy(() -> service.listPatientIdProofs(patientId))
                .isInstanceOf(AuthorizationException.class);
        verify(patientRepository, never()).findByIdAndOrganizationIdAndBranchId(any(), any(), any());
    }

    @Test
    void patientIdProofViewRejectsADocumentAttachedToAnotherPatient() {
        stubIdentity();
        stubScopedPatient();
        UUID documentId = UUID.randomUUID();
        Document foreignPatientDocument = new Document();
        foreignPatientDocument.setId(documentId);
        foreignPatientDocument.setOrganizationId(organizationId);
        foreignPatientDocument.setBranchId(branchId);
        foreignPatientDocument.setPatientId(UUID.randomUUID());
        foreignPatientDocument.setEntityType("PATIENT_ID_PROOF");
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.of(foreignPatientDocument));

        assertThatThrownBy(() -> service.viewPatientIdProof(patientId, documentId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Document not found");
        verify(storage, never()).retrieve(any());
    }

    @Test
    void patientIdProofViewRejectsDocumentsFromAnotherBranch() {
        stubIdentity();
        stubScopedPatient();
        UUID documentId = UUID.randomUUID();
        Document foreignBranchDocument = new Document();
        foreignBranchDocument.setId(documentId);
        foreignBranchDocument.setOrganizationId(organizationId);
        foreignBranchDocument.setBranchId(UUID.randomUUID());
        foreignBranchDocument.setPatientId(patientId);
        foreignBranchDocument.setEntityType("PATIENT_ID_PROOF");
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.of(foreignBranchDocument));

        assertThatThrownBy(() -> service.viewPatientIdProof(patientId, documentId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Document not found");
        verify(storage, never()).retrieve(any());
    }

    @Test
    void patientIdProofListViewAndDeleteArePatientAndBranchScoped() {
        stubIdentity();
        stubScopedPatient();
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setOrganizationId(organizationId);
        document.setBranchId(branchId);
        document.setPatientId(patientId);
        document.setEntityType("PATIENT_ID_PROOF");
        document.setStatus("ACTIVE");
        document.setFileName("proof.pdf");
        document.setMimeType("application/pdf");
        Document foreignBranchDocument = new Document();
        foreignBranchDocument.setId(UUID.randomUUID());
        foreignBranchDocument.setOrganizationId(organizationId);
        foreignBranchDocument.setBranchId(UUID.randomUUID());
        foreignBranchDocument.setPatientId(patientId);
        foreignBranchDocument.setEntityType("PATIENT_ID_PROOF");
        foreignBranchDocument.setStatus("ACTIVE");
        DocumentVersion version = new DocumentVersion();
        version.setDocumentId(documentId);
        version.setVersionNumber(1);
        version.setFileName("proof.pdf");
        version.setMimeType("application/pdf");
        version.setStorageKey("opaque-proof-key");
        when(documentRepository.findByPatientIdAndOrganizationIdOrderByCreatedAtDesc(patientId, organizationId))
                .thenReturn(List.of(document, foreignBranchDocument));
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.of(document));
        when(versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId))
                .thenReturn(Optional.of(version));
        when(versionRepository.findByDocumentIdOrderByVersionNumberAsc(documentId))
                .thenReturn(List.of(version));
        when(storage.retrieve("opaque-proof-key")).thenReturn("%PDF-1.7".getBytes(StandardCharsets.US_ASCII));

        assertThat(service.listPatientIdProofs(patientId)).singleElement()
                .extracting(response -> response.id()).isEqualTo(documentId);
        assertThat(service.viewPatientIdProof(patientId, documentId).mimeType()).isEqualTo("application/pdf");
        service.deletePatientIdProof(patientId, documentId);

        verify(storage).delete("opaque-proof-key");
        verify(versionRepository).deleteAll(List.of(version));
        verify(documentRepository).delete(document);
    }

    @Test
    void patientIdProofDocumentCannotUseTheGenericSignedDownloadRoute() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setEntityType("PATIENT_ID_PROOF");
        String token = tokenService.issue(documentId).token();
        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        assertThatThrownBy(() -> service.download(documentId, token))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("patient-scoped");
        verify(storage, never()).retrieve(any());
    }

    @Test
    void addVersionIncrementsVersionNumber() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId); document.setStatus("ACTIVE"); document.setStatus("ACTIVE");
        document.setOrganizationId(organizationId);
        stubIdentity();
        when(documentRepository.findForUpdate(documentId, organizationId))
                .thenReturn(Optional.of(document));
        DocumentVersion existing = new DocumentVersion();
        existing.setVersionNumber(2);
        when(versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId))
                .thenReturn(Optional.of(existing));
        when(versionRepository.save(any(DocumentVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

        String content = Base64.getEncoder().encodeToString("v3".getBytes(StandardCharsets.UTF_8));
        DocumentResponse response = service.addVersion(documentId,
                new DocumentVersionRequest("v3.txt", "text/plain", content));

        assertThat(response.currentVersion()).isEqualTo(3);
        verify(documentRepository).save(document);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void getRejectsDocumentFromAnotherOrganization() {
        UUID documentId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(documentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void downloadRejectsTokenForDifferentDocument() {
        UUID documentId = UUID.randomUUID();
        UUID otherDocument = UUID.randomUUID();
        String token = tokenService.issue(otherDocument).token();

        assertThatThrownBy(() -> service.download(documentId, token))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void downloadVerifiesTokenAndReturnsContent() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId); document.setStatus("ACTIVE");
        document.setOrganizationId(organizationId);
        DocumentVersion version = new DocumentVersion();
        version.setVersionNumber(1);
        version.setStorageKey("org/x/2026/01/key-report.txt");
        version.setFileName("report.txt");
        version.setMimeType("text/plain");
        when(documentRepository.findById(documentId))
                .thenReturn(Optional.of(document));
        when(versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId))
                .thenReturn(Optional.of(version));
        when(storage.retrieve("org/x/2026/01/key-report.txt")).thenReturn("hello".getBytes(StandardCharsets.UTF_8));

        String token = tokenService.issue(documentId).token();
        DocumentService.DownloadContent content = service.download(documentId, token);

        assertThat(content.fileName()).isEqualTo("report.txt");
        assertThat(content.contentAsText()).isEqualTo("hello");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveRequiresDeletePermission() {
        UUID documentId = UUID.randomUUID();
        doThrow(new AuthorizationException("ACCESS_DENIED", "denied"))
                .when(authorizationService).requirePermission(eq("DOCUMENT_DELETE"));

        assertThatThrownBy(() -> service.archive(documentId))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void issueDownloadReturnsShortLivedGrant() {
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId); document.setStatus("ACTIVE");
        document.setOrganizationId(organizationId);
        DocumentVersion version = new DocumentVersion();
        version.setVersionNumber(1);
        version.setFileName("report.txt");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(documentRepository.findByIdAndOrganizationId(documentId, organizationId))
                .thenReturn(Optional.of(document));
        when(versionRepository.findFirstByDocumentIdOrderByVersionNumberDesc(documentId))
                .thenReturn(Optional.of(version));

        DocumentDownloadResponse response = service.issueDownload(documentId);

        assertThat(response.downloadUrl()).contains("/api/v1/documents/" + documentId + "/content?token=");
        assertThat(response.expiresAt()).isNotNull();
    }
}
