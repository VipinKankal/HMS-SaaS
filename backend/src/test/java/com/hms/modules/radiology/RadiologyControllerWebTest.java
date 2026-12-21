package com.hms.modules.radiology;

import com.hms.modules.radiology.dto.request.RadiologyScheduleRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.radiology.controller.RadiologyModalityController;
import com.hms.modules.radiology.controller.RadiologyOrderController;
import com.hms.modules.radiology.controller.RadiologyProcedureCategoryController;
import com.hms.modules.radiology.controller.RadiologyProcedureController;
import com.hms.modules.radiology.controller.RadiologyReportController;
import com.hms.modules.radiology.controller.RadiologyStudyController;
import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.request.RadiologyOrderRequest;
import com.hms.modules.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.modules.radiology.dto.request.RadiologyReportRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.dto.response.RadiologyOrderResponse;
import com.hms.modules.radiology.dto.response.RadiologyReportResponse;
import com.hms.modules.radiology.dto.response.RadiologyStudyResponse;
import com.hms.modules.radiology.service.RadiologyModalityService;
import com.hms.modules.radiology.service.RadiologyOrderService;
import com.hms.modules.radiology.service.RadiologyProcedureCategoryService;
import com.hms.modules.radiology.service.RadiologyProcedureService;
import com.hms.modules.radiology.service.RadiologyReportService;
import com.hms.modules.radiology.service.RadiologyStudyService;
@ExtendWith(MockitoExtension.class)
class RadiologyControllerWebTest {

    @Mock
    private RadiologyModalityService modalityService;

    @Mock
    private RadiologyProcedureCategoryService categoryService;

    @Mock
    private RadiologyProcedureService procedureService;

    @Mock
    private RadiologyOrderService orderService;

    @Mock
    private RadiologyStudyService studyService;

    @Mock
    private RadiologyReportService reportService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new RadiologyModalityController(modalityService),
                        new RadiologyProcedureCategoryController(categoryService),
                        new RadiologyProcedureController(procedureService),
                        new RadiologyOrderController(orderService, studyService),
                        new RadiologyStudyController(studyService, reportService),
                        new RadiologyReportController(reportService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void modalityListReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(modalityService.list(any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/radiology/modalities")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void customModalityCreateReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(modalityService.create(any(RadiologyModalityRequest.class)))
                .thenReturn(new RadiologyModalityResponse(id, UUID.randomUUID(), UUID.randomUUID(),
                        null, "Custom CT", "RM001", null, null, null, "ACTIVE", Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/modalities")
                        .contentType("application/json")
                        .content("{\"name\":\"Custom CT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Custom CT"))
                .andExpect(jsonPath("$.data.code").value("RM001"));
    }

    @Test
    void createProcedureWithDuplicateCodeReturnsConflict() throws Exception {
        when(procedureService.create(any(RadiologyProcedureRequest.class)))
                .thenThrow(new com.hms.common.exception.ConflictException(
                        "RADIOLOGY_PROCEDURE_CODE_CONFLICT", "A radiology procedure with this code already exists"));

        mockMvc.perform(post("/api/v1/radiology/procedures")
                        .contentType("application/json")
                        .content("{\"name\":\"Chest X-Ray\",\"code\":\"XRC\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("RADIOLOGY_PROCEDURE_CODE_CONFLICT"));
    }

    @Test
    void orderListReturnsStandardEnvelope() throws Exception {
        when(orderService.list(any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/radiology/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    void createRadiologyOrderReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(orderService.create(any(RadiologyOrderRequest.class)))
                .thenReturn(new RadiologyOrderResponse(id, UUID.randomUUID(), UUID.randomUUID(),
                        UUID.randomUUID(), null, null, UUID.randomUUID(), null,
                        "RAD-000001", "ORDERED", "ROUTINE", "chest pain",
                        Instant.now(), Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/orders")
                        .contentType("application/json")
                        .content("""
                                {"patientId":"%s","procedureId":"%s","displayedBookingAt":"2026-12-21T21:16:00"}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.accessionNumber").value("RAD-000001"))
                .andExpect(jsonPath("$.data.status").value("ORDERED"));
    }

    @Test
    void createRadiologyOrderRequiresDisplayedBookingAt() throws Exception {
        mockMvc.perform(post("/api/v1/radiology/orders")
                        .contentType("application/json")
                        .content("""
                                {"patientId":"%s","procedureId":"%s"}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void scheduleRadiologyOrderReturnsStudyEnvelope() throws Exception {
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        when(studyService.schedule(any(UUID.class), any(RadiologyScheduleRequest.class)))
                .thenReturn(new RadiologyStudyResponse(studyId, orderId, UUID.randomUUID(),
                        null, null, null, "RAD-000001", null, "SCHEDULED", null, null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/orders/{orderId}/schedule", orderId)
                        .contentType("application/json")
                        .content("{\"modalityId\":\"%s\"}".formatted(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.id").value(studyId.toString()));
    }

    @Test
    void startRadiologyStudyReturnsInProgressEnvelope() throws Exception {
        UUID studyId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        when(studyService.start(studyId))
                .thenReturn(new RadiologyStudyResponse(studyId, orderId, UUID.randomUUID(),
                        null, null, null, null, Instant.now(), "IN_PROGRESS", null, null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/studies/{studyId}/start", studyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void invalidStudyTransitionReturnsConflict() throws Exception {
        UUID studyId = UUID.randomUUID();
        when(studyService.complete(studyId))
                .thenThrow(new InvalidStateTransitionException("Invalid radiology study status transition"));

        mockMvc.perform(post("/api/v1/radiology/studies/{studyId}/complete", studyId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void getReportForStudyReturnsEnvelope() throws Exception {
        UUID studyId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        when(reportService.getByStudy(studyId))
                .thenReturn(new RadiologyReportResponse(reportId, studyId, UUID.randomUUID(),
                        "RRPT-000001", "no findings", "normal", "FINALIZED",
                        Instant.now(), Instant.now(), null, null, Instant.now(), Instant.now()));

        mockMvc.perform(get("/api/v1/radiology/studies/{studyId}/report", studyId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reportNumber").value("RRPT-000001"))
                .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }

    @Test
    void createReportForStudyReturnsCreatedEnvelope() throws Exception {
        UUID studyId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        when(reportService.createPreliminary(any(UUID.class), any(RadiologyReportRequest.class)))
                .thenReturn(new RadiologyReportResponse(reportId, studyId, UUID.randomUUID(),
                        "RRPT-000002", "findings", "impression", "PRELIMINARY",
                        Instant.now(), null, null, null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/studies/{studyId}/report", studyId)
                        .contentType("application/json")
                        .content("{\"findings\":\"findings\",\"impression\":\"impression\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PRELIMINARY"))
                .andExpect(jsonPath("$.data.reportNumber").value("RRPT-000002"));
    }

    @Test
    void finalizeReportReturnsFinalizedEnvelope() throws Exception {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        when(reportService.finalize(reportId))
                .thenReturn(new RadiologyReportResponse(reportId, studyId, UUID.randomUUID(),
                        "RRPT-000001", "findings", "impression", "FINALIZED",
                        Instant.now(), Instant.now(), null, null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/reports/{reportId}/finalize", reportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }

    @Test
    void amendReportReturnsAmendedEnvelope() throws Exception {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        when(reportService.amend(reportId))
                .thenReturn(new RadiologyReportResponse(reportId, studyId, UUID.randomUUID(),
                        "RRPT-000001", "findings", "impression", "AMENDED",
                        Instant.now(), Instant.now(), Instant.now(), null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/radiology/reports/{reportId}/amend", reportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("AMENDED"));
    }

    @Test
    void updateReportReturnsUpdatedEnvelope() throws Exception {
        UUID reportId = UUID.randomUUID();
        UUID studyId = UUID.randomUUID();
        when(reportService.update(any(UUID.class), any(RadiologyReportRequest.class)))
                .thenReturn(new RadiologyReportResponse(reportId, studyId, UUID.randomUUID(),
                        "RRPT-000001", "updated findings", "updated impression", "PRELIMINARY",
                        Instant.now(), null, null, null, Instant.now(), Instant.now()));

        mockMvc.perform(put("/api/v1/radiology/reports/{reportId}", reportId)
                        .contentType("application/json")
                        .content("{\"findings\":\"updated findings\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.findings").value("updated findings"));
    }
}
