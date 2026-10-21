package com.hms.modules.document;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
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
                storage, new StorageKeyFactory(), tokenService, authorizationService, auditService, patientRepository);
    }

    private AuthenticatedUser user() {
        return new AuthenticatedUser(userId, UUID.randomUUID(), organizationId, branchId, Set.of(), Set.of(), 1L);
    }

    private void stubIdentity() {
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.currentUser()).thenReturn(user());
        lenient().when(authorizationService.currentUserId()).thenReturn(userId);
        lenient().when(storage.providerName()).thenReturn("local");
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
