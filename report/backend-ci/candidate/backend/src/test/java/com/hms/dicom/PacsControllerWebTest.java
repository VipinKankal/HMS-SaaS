package com.hms.modules.dicom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.modules.dicom.controller.PacsController;
import com.hms.modules.dicom.dto.request.PacsStudyRegistrationRequest;
import com.hms.modules.dicom.dto.response.DicomStudyDetailResponse;
import com.hms.modules.dicom.dto.response.PacsHealthResponse;
import com.hms.modules.dicom.dto.response.PacsViewerResponse;
import com.hms.modules.dicom.service.PacsService;
@ExtendWith(MockitoExtension.class)
class PacsControllerWebTest {

    @Mock
    private PacsService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PacsController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private DicomStudyDetailResponse detail(UUID id) {
        return new DicomStudyDetailResponse(id, UUID.randomUUID(), "1.2.3", "RAD-000001",
                UUID.randomUUID(), "orthanc", "PACS-1", LocalDate.now(), "CHEST", "REGISTERED",
                List.of(), Instant.now(), Instant.now());
    }

    @Test
    void registerStudyReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.registerStudy(any(PacsStudyRegistrationRequest.class))).thenReturn(detail(id));

        mockMvc.perform(post("/api/v1/pacs/studies")
                        .contentType("application/json")
                        .content("{\"radiologyStudyId\":\"%s\",\"modality\":\"CT\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.studyInstanceUid").value("1.2.3"))
                .andExpect(jsonPath("$.data.status").value("REGISTERED"));
    }

    @Test
    void registerStudyWithoutRadiologyStudyReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/pacs/studies")
                        .contentType("application/json")
                        .content("{\"modality\":\"CT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0]").value("radiologyStudyId: radiologyStudyId is required"));
    }

    @Test
    void registerStudyConflictReturnsConflict() throws Exception {
        when(service.registerStudy(any(PacsStudyRegistrationRequest.class)))
                .thenThrow(new ConflictException("PACS_STUDY_ALREADY_REGISTERED", "duplicate"));

        mockMvc.perform(post("/api/v1/pacs/studies")
                        .contentType("application/json")
                        .content("{\"radiologyStudyId\":\"%s\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PACS_STUDY_ALREADY_REGISTERED"));
    }

    @Test
    void getStudyReturnsEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getStudy(id)).thenReturn(detail(id));

        mockMvc.perform(get("/api/v1/pacs/studies/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.studyInstanceUid").value("1.2.3"));
    }

    @Test
    void viewerReturnsEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getViewerUrl(id)).thenReturn(new PacsViewerResponse(id, "1.2.3", "https://viewer.test/1.2.3"));

        mockMvc.perform(get("/api/v1/pacs/studies/{id}/viewer", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewerUrl").value("https://viewer.test/1.2.3"));
    }

    @Test
    void healthReturnsEnvelope() throws Exception {
        when(service.healthCheck()).thenReturn(new PacsHealthResponse("UP", "reachable"));

        mockMvc.perform(get("/api/v1/pacs/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));
    }

    @Test
    void unconfiguredPacsReturnsServiceUnavailable() throws Exception {
        when(service.syncStudy(any(UUID.class)))
                .thenThrow(new ExternalServiceException("PACS_NOT_CONFIGURED", "PACS integration is not configured"));

        mockMvc.perform(post("/api/v1/pacs/studies/{id}/sync", UUID.randomUUID()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("PACS_NOT_CONFIGURED"));
    }

    @Test
    void fetchInstanceWithoutSopReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/pacs/studies/{id}/instances", UUID.randomUUID())
                        .contentType("application/json")
                        .content("{\"seriesInstanceUid\":\"1.1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }
}
