package com.hms.modules.document;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.document.controller.PatientDocumentController;
import com.hms.modules.document.service.DocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PatientDocumentControllerWebTest {

    @Mock
    private DocumentService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PatientDocumentController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void uploadRequiresPatientCreatePermissionAndReturnsForbidden() throws Exception {
        UUID patientId = UUID.randomUUID();
        MockMultipartFile file = new MockMultipartFile("file", "proof.pdf", "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing PATIENT_CREATE"))
                .when(service).createPatientIdProof(
                        eq(patientId), eq("PAN Card"), any(MultipartFile.class), eq("upload-attempt"));

        mockMvc.perform(multipart("/api/v1/patients/{patientId}/documents", patientId)
                        .file(file)
                        .param("documentType", "PAN Card")
                        .header("Idempotency-Key", "upload-attempt"))
                .andExpect(status().isForbidden());
    }

    @Test
    void acceptsMultipartPatientIdProofUpload() throws Exception {
        UUID patientId = UUID.randomUUID();
        MockMultipartFile file = new MockMultipartFile("file", "proof.pdf", "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        when(service.createPatientIdProof(eq(patientId), eq("PAN Card"), any(MultipartFile.class), eq(null)))
                .thenReturn(null);

        mockMvc.perform(multipart("/api/v1/patients/{patientId}/documents", patientId)
                        .file(file)
                        .param("documentType", "PAN Card"))
                .andExpect(status().isCreated());

        verify(service).createPatientIdProof(eq(patientId), eq("PAN Card"), any(MultipartFile.class), eq(null));
    }

    @Test
    void patientScopedViewReturnsInlineNoStoreContent() throws Exception {
        UUID patientId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        byte[] content = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        when(service.viewPatientIdProof(patientId, documentId))
                .thenReturn(new DocumentService.DownloadContent("proof.pdf", "application/pdf", content));

        mockMvc.perform(get("/api/v1/patients/{patientId}/documents/{documentId}", patientId, documentId))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "inline; filename=\"proof.pdf\""))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(content));
    }

    @Test
    void patientScopedViewRequiresPatientViewPermission() throws Exception {
        UUID patientId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        when(service.viewPatientIdProof(patientId, documentId))
                .thenThrow(new AuthorizationException("ACCESS_DENIED", "Missing PATIENT_VIEW"));

        mockMvc.perform(get("/api/v1/patients/{patientId}/documents/{documentId}", patientId, documentId))
                .andExpect(status().isForbidden());
    }

    @Test
    void patientScopedDeleteRemovesOnlyTheRequestedDocument() throws Exception {
        UUID patientId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        doNothing().when(service).deletePatientIdProof(patientId, documentId);

        mockMvc.perform(delete("/api/v1/patients/{patientId}/documents/{documentId}", patientId, documentId))
                .andExpect(status().isNoContent());

        verify(service).deletePatientIdProof(patientId, documentId);
    }
}
