package com.hms.modules.laboratory;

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
import com.hms.modules.laboratory.controller.LabOrderController;
import com.hms.modules.laboratory.controller.LabReportController;
import com.hms.modules.laboratory.controller.LabResultController;
import com.hms.modules.laboratory.controller.LabSampleController;
import com.hms.modules.laboratory.controller.LabTestMasterController;
import com.hms.modules.laboratory.controller.SampleTypeController;
import com.hms.modules.laboratory.dto.request.LabOrderRequest;
import com.hms.modules.laboratory.dto.request.LabSampleRequest;
import com.hms.modules.laboratory.dto.request.LabTestMasterRequest;
import com.hms.modules.laboratory.dto.response.LabOrderResponse;
import com.hms.modules.laboratory.dto.response.LabReportResponse;
import com.hms.modules.laboratory.dto.response.LabResultResponse;
import com.hms.modules.laboratory.dto.response.LabSampleResponse;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.laboratory.service.LabReportService;
import com.hms.modules.laboratory.service.LabResultService;
import com.hms.modules.laboratory.service.LabSampleService;
import com.hms.modules.laboratory.service.LabTestMasterService;
import com.hms.modules.laboratory.service.SampleTypeService;
@ExtendWith(MockitoExtension.class)
class LaboratoryControllerWebTest {

    @Mock
    private LabTestMasterService labTestMasterService;

    @Mock
    private SampleTypeService sampleTypeService;

    @Mock
    private LabOrderService labOrderService;

    @Mock
    private LabSampleService labSampleService;

    @Mock
    private LabResultService labResultService;

    @Mock
    private LabReportService labReportService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new LabTestMasterController(labTestMasterService),
                        new SampleTypeController(sampleTypeService),
                        new LabOrderController(labOrderService),
                        new LabSampleController(labSampleService),
                        new LabResultController(labResultService),
                        new LabReportController(labReportService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void labTestMasterListReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(labTestMasterService.list(any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/lab-test-masters")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void createLabTestMasterWithBlankNameReturnsValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/lab-test-masters")
                        .contentType("application/json")
                        .content("{\"code\":\"CBC\",\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0]").value("name: must not be blank"));
    }

    @Test
    void duplicateLabTestMasterReturnsConflict() throws Exception {
        when(labTestMasterService.create(any(LabTestMasterRequest.class)))
                .thenThrow(new com.hms.common.exception.ConflictException(
                        "LAB_TEST_MASTER_CODE_CONFLICT", "A lab test master with this code already exists"));

        mockMvc.perform(post("/api/v1/lab-test-masters")
                        .contentType("application/json")
                        .content("{\"code\":\"CBC\",\"name\":\"Complete Blood Count\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("LAB_TEST_MASTER_CODE_CONFLICT"));
    }

    @Test
    void labOrderListReturnsStandardEnvelope() throws Exception {
        when(labOrderService.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/lab-orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    void createLabOrderReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        when(labOrderService.create(any(LabOrderRequest.class)))
                .thenReturn(new LabOrderResponse(id, UUID.randomUUID(), UUID.randomUUID(), patientId,
                        null, null, "LAB-000001", null, "ROUTINE", null, "ORDERED", Instant.now(),
                        List.of(), Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/lab-orders")
                        .contentType("application/json")
                        .content("""
                                {"patientId":"%s","displayedBookingAt":"2026-12-21T21:07:00","items":[{"labTestMasterId":"%s"}]}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.orderNumber").value("LAB-000001"));
    }

    @Test
    void createLabOrderRequiresDisplayedBookingAt() throws Exception {
        mockMvc.perform(post("/api/v1/lab-orders")
                        .contentType("application/json")
                        .content("""
                                {"patientId":"%s","items":[{"labTestMasterId":"%s"}]}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void collectLabSampleReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID labOrderId = UUID.randomUUID();
        when(labSampleService.collect(any(UUID.class), any(LabSampleRequest.class)))
                .thenReturn(new LabSampleResponse(id, labOrderId, null, "SMP-ABC12345", "COLLECTED",
                        Instant.now(), null, null, null, null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/lab-samples/order/{labOrderId}", labOrderId)
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("COLLECTED"))
                .andExpect(jsonPath("$.data.barcode").value("SMP-ABC12345"));
    }

    @Test
    void finalizeLabResultReturnsFinalizedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        when(labResultService.finalize(id))
                .thenReturn(new LabResultResponse(id, UUID.randomUUID(), "FINALIZED", null,
                        null, null, null, null, null, Instant.now(), null, List.of(),
                        Instant.now(), Instant.now()));

        mockMvc.perform(put("/api/v1/lab-results/{id}/finalize", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }

    @Test
    void invalidResultTransitionReturnsConflict() throws Exception {
        UUID id = UUID.randomUUID();
        when(labResultService.verify(id))
                .thenThrow(new InvalidStateTransitionException("Invalid lab result status transition"));

        mockMvc.perform(put("/api/v1/lab-results/{id}/verify", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void generateLabReportReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID labOrderId = UUID.randomUUID();
        when(labReportService.generate(labOrderId))
                .thenReturn(new LabReportResponse(id, labOrderId, "RPT-000001", "FINALIZED",
                        Instant.now(), Instant.now(), null, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/v1/lab-reports/order/{labOrderId}/generate", labOrderId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reportNumber").value("RPT-000001"))
                .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }
}