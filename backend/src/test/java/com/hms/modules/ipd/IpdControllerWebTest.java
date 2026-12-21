package com.hms.modules.ipd;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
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
import com.hms.modules.ipd.controller.AdmissionTypeController;
import com.hms.modules.ipd.controller.BedController;
import com.hms.modules.ipd.controller.DischargeController;
import com.hms.modules.ipd.controller.WardController;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.dto.response.AdmissionTypeOptionResponse;
import com.hms.modules.ipd.dto.response.BedTransferHistoryResponse;
import com.hms.modules.ipd.dto.response.DischargeResponse;
import com.hms.modules.ipd.service.AdmissionDoctorService;
import com.hms.modules.ipd.service.AdmissionService;
import com.hms.modules.ipd.service.AdmissionTypeService;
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
    private AdmissionTypeService admissionTypeService;

    @Mock
    private BedAssignmentService bedAssignmentService;

    @Mock
    private DischargeService dischargeService;

    @Mock
    private com.hms.common.idempotency.IdempotencyService idempotencyService;

    @Mock
    private AdmissionDoctorService admissionDoctorService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new WardController(wardService),
                        new BedController(bedService),
                        new AdmissionTypeController(admissionTypeService),
                        new AdmissionController(admissionService, bedAssignmentService,
                                dischargeService, admissionDoctorService),
                        new DischargeController(dischargeService, idempotencyService))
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
                .content("{\"patientId\":\"" + patientId
                        + "\",\"admissionTypeCode\":\"EMERGENCY\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.status").value("ADMITTED"));
    }

    @Test
    void createAdmissionReturnsPersistedFinancialOutcomeAndForwardsPayNowFields() throws Exception {
        UUID id = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();
        AdmissionResponse response = new AdmissionResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), patientId, null, "ADM-000003", null,
                Instant.now(), null, "ADMITTED", "Observation", Instant.now(), Instant.now(),
                "EMERGENCY", "Emergency", null, "OPD", "ROUTINE",
                null, null, null, null, null, "SELF_PAY",
                null, null, null, null, null,
                new BigDecimal("500.00"), null,
                null, null, null, null, null, null, null,
                "BILLED", billId, "BL-300", new BigDecimal("2500.00"),
                new BigDecimal("400.00"), new BigDecimal("2100.00"), "SUCCESS",
                receiptId, "RCP-300", false);
        when(admissionService.create(any(AdmissionRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admissions")
                        .contentType("application/json")
                        .content("{\"patientId\":\"" + patientId
                                + "\",\"admissionTypeCode\":\"EMERGENCY\",\"paymentChoice\":\"PAY_NOW\""
                                + ",\"paymentMethodId\":\"" + methodId
                                + "\",\"amountReceived\":400.00,\"estimatedDepositAmount\":500.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.billingStatus").value("BILLED"))
                .andExpect(jsonPath("$.data.billId").value(billId.toString()))
                .andExpect(jsonPath("$.data.billNumber").value("BL-300"))
                .andExpect(jsonPath("$.data.totalCharges").value(2500.00))
                .andExpect(jsonPath("$.data.paidAmount").value(400.00))
                .andExpect(jsonPath("$.data.outstandingAmount").value(2100.00))
                .andExpect(jsonPath("$.data.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.data.receiptId").value(receiptId.toString()))
                .andExpect(jsonPath("$.data.receiptNumber").value("RCP-300"))
                .andExpect(jsonPath("$.data.financialReviewRequired").value(false));

        ArgumentCaptor<AdmissionRequest> request = ArgumentCaptor.forClass(AdmissionRequest.class);
        verify(admissionService).create(request.capture());
        org.assertj.core.api.Assertions.assertThat(request.getValue().paymentChoice()).isEqualTo("PAY_NOW");
        org.assertj.core.api.Assertions.assertThat(request.getValue().paymentMethodId()).isEqualTo(methodId);
        org.assertj.core.api.Assertions.assertThat(request.getValue().amountReceived())
                .isEqualByComparingTo("400.00");
        org.assertj.core.api.Assertions.assertThat(request.getValue().estimatedDepositAmount())
                .isEqualByComparingTo("500.00");
    }

    @Test
    void admissionTypeOptionsReturnsEnumCodesAndLabels() throws Exception {
        when(admissionTypeService.options()).thenReturn(List.of(
                new AdmissionTypeOptionResponse("EMERGENCY", "Emergency"),
                new AdmissionTypeOptionResponse("ELECTIVE", "Elective"),
                new AdmissionTypeOptionResponse("MEDICAL", "Medical"),
                new AdmissionTypeOptionResponse("SURGICAL", "Surgical"),
                new AdmissionTypeOptionResponse("MATERNITY", "Maternity"),
                new AdmissionTypeOptionResponse("DAY_CARE", "Day Care"),
                new AdmissionTypeOptionResponse("OBSERVATION", "Observation"),
                new AdmissionTypeOptionResponse("TRANSFER", "Inter-hospital Transfer")));

        mockMvc.perform(get("/api/v1/admission-types/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].code").value("EMERGENCY"))
                .andExpect(jsonPath("$.data[0].label").value("Emergency"))
                .andExpect(jsonPath("$.data[1].code").value("ELECTIVE"))
                .andExpect(jsonPath("$.data[1].label").value("Elective"))
                .andExpect(jsonPath("$.data[7].code").value("TRANSFER"))
                .andExpect(jsonPath("$.data[7].label").value("Inter-hospital Transfer"));
    }

    @Test
    void createAdmissionForwardsEnumCode() throws Exception {
        UUID patientId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        AdmissionResponse response = new AdmissionResponse(
                id, UUID.randomUUID(), UUID.randomUUID(), patientId, null, "ADM-000002", null,
                Instant.now(), null, "ADMITTED", "Observation", Instant.now(), Instant.now(),
                "EMERGENCY", "Emergency", null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
        when(admissionService.create(any(AdmissionRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admissions")
                        .contentType("application/json")
                        .content("{\"patientId\":\"" + patientId
                                + "\",\"admissionTypeCode\":\"EMERGENCY\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.admissionTypeCode").value("EMERGENCY"));

        ArgumentCaptor<AdmissionRequest> request = ArgumentCaptor.forClass(AdmissionRequest.class);
        verify(admissionService).create(request.capture());
        org.assertj.core.api.Assertions.assertThat(request.getValue().admissionTypeCode())
                .isEqualTo("EMERGENCY");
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
                null, null, null, null, null, null, null, null, null, null, "FINALIZED", Instant.now(), UUID.randomUUID(), Instant.now(),
                Instant.now(), Instant.now(), null, null);
        when(idempotencyService.execute(
                org.mockito.ArgumentMatchers.eq("discharge-finalize:" + dischargeId),
                org.mockito.ArgumentMatchers.eq("DISCHARGE_FINALIZE:" + dischargeId),
                org.mockito.ArgumentMatchers.eq("IPD_DISCHARGE"),
                org.mockito.ArgumentMatchers.eq(dischargeId),
                org.mockito.ArgumentMatchers.eq(DischargeResponse.class),
                any())).thenReturn(response);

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

    @Test
    void bedTransferHistoryReturnsStandardEnvelope() throws Exception {
        UUID admissionId = UUID.randomUUID();
        UUID oldBedId = UUID.randomUUID();
        UUID newBedId = UUID.randomUUID();
        UUID oldAssignmentId = UUID.randomUUID();
        UUID newAssignmentId = UUID.randomUUID();
        Instant transferredAt = Instant.parse("2026-12-20T08:00:00Z");
        when(bedAssignmentService.transferHistory(admissionId)).thenReturn(List.of(
                new BedTransferHistoryResponse(
                        new BedTransferHistoryResponse.BedPlacement(
                                oldBedId, oldAssignmentId, "North", "101", "A"),
                        new BedTransferHistoryResponse.BedPlacement(
                                newBedId, newAssignmentId, "South", "202", "B"),
                        transferredAt, "Clinical requirement", UUID.randomUUID(), "Asha Verma")));

        mockMvc.perform(get("/api/v1/admissions/{id}/bed-transfer-history", admissionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].oldBed.id").value(oldBedId.toString()))
                .andExpect(jsonPath("$.data[0].oldBed.assignmentId").value(oldAssignmentId.toString()))
                .andExpect(jsonPath("$.data[0].newBed.wardName").value("South"))
                .andExpect(jsonPath("$.data[0].transferredAt").value("2026-12-20T08:00:00Z"))
                .andExpect(jsonPath("$.data[0].performedByName").value("Asha Verma"));
        verify(bedAssignmentService).transferHistory(admissionId);
    }

    @Test
    void bedTransferAcceptsTheRequiredPaymentChoice() throws Exception {
        UUID admissionId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/admissions/{id}/bed-transfer", admissionId)
                        .contentType("application/json")
                        .content("{\"bedId\":\"" + bedId
                                + "\",\"reason\":\"Clinical requirement\",\"paymentChoice\":\"PAY_NOW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<BedAssignmentRequest> request = ArgumentCaptor.forClass(BedAssignmentRequest.class);
        verify(bedAssignmentService).transferBed(org.mockito.ArgumentMatchers.eq(admissionId), request.capture());
        org.assertj.core.api.Assertions.assertThat(request.getValue().paymentChoice()).isEqualTo("PAY_NOW");
    }
}
