package com.hms.modules.ipd;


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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.controller.AdmissionController;
import com.hms.modules.ipd.controller.BedController;
import com.hms.modules.ipd.controller.DischargeController;
import com.hms.modules.ipd.controller.WardController;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.service.AdmissionDoctorService;
import com.hms.modules.ipd.service.AdmissionService;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.BedService;
import com.hms.modules.ipd.service.DischargeService;
import com.hms.modules.ipd.service.WardService;
@ExtendWith(MockitoExtension.class)
class IpdControllerWebTest {

    @Mock
    private WardService wardService;

    @Mock
    private BedService bedService;

    @Mock
    private AdmissionService admissionService;

    @Mock
    private BedAssignmentService bedAssignmentService;

    @Mock
    private DischargeService dischargeService;

    @Mock
    private AdmissionDoctorService admissionDoctorService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new WardController(wardService),
                        new BedController(bedService),
                        new AdmissionController(admissionService, bedAssignmentService,
                                dischargeService, admissionDoctorService),
                        new DischargeController(dischargeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listWardsReturnsStandardEnvelopeAndEchoesRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        when(wardService.list(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/wards")
                        .requestAttr(RequestIdFilter.REQUEST_ATTRIBUTE, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void availableBedsReturnsStandardEnvelope() throws Exception {
        when(bedService.listAvailable(any(), any(), anyInt(), anyInt()))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/beds/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    void createAdmissionReturnsCreatedEnvelope() throws Exception {
        UUID id = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        AdmissionResponse response = new AdmissionResponse(id, UUID.randomUUID(), UUID.randomUUID(), patientId,
                null, "ADM-000001", null, Instant.now(), null, "ADMITTED", null, Instant.now(), Instant.now());
        when(admissionService.create(any(AdmissionRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admissions")
                        .contentType("application/json")
                        .content("{\"patientId\":\"" + patientId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.status").value("ADMITTED"));
    }

    @Test
    void invalidAdmissionStatusReturnsConflict() throws Exception {
        UUID id = UUID.randomUUID();
        when(admissionService.changeStatus(id, "ADMITTED"))
                .thenThrow(new InvalidStateTransitionException("Discharge status transition is not allowed"));

        mockMvc.perform(post("/api/v1/admissions/{id}/status", id)
                        .contentType("application/json")
                        .content("{\"status\":\"ADMITTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void finalizeDischargeReturnsOk() throws Exception {
        UUID dischargeId = UUID.randomUUID();
        DischargeResponse response = new DischargeResponse(dischargeId, UUID.randomUUID(), "DIS-000001",
                null, null, null, null, null, null, "FINALIZED", Instant.now(), UUID.randomUUID(), Instant.now(),
                Instant.now(), Instant.now());
        when(dischargeService.finalize(dischargeId)).thenReturn(response);

        mockMvc.perform(post("/api/v1/discharges/{id}/finalize", dischargeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("FINALIZED"));
    }

    @Test
    void activeBedAssignmentReturnsStandardEnvelope() throws Exception {
        UUID admissionId = UUID.randomUUID();
        when(bedAssignmentService.activeAssignment(admissionId)).thenReturn(null);

        mockMvc.perform(get("/api/v1/admissions/{id}/bed-assignment", admissionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").doesNotExist());
    }
}
