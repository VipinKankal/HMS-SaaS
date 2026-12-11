package com.hms.modules.appointment;

import com.hms.common.idempotency.IdempotencyService;
import com.hms.modules.appointment.controller.AppointmentController;
import com.hms.modules.appointment.dto.request.AppointmentMixedPaymentRequest;
import com.hms.modules.appointment.dto.response.AppointmentMixedPaymentResponse;
import com.hms.modules.appointment.dto.response.AppointmentPaymentHistoryResponse;
import com.hms.modules.appointment.service.AppointmentBillingService;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AppointmentControllerPaymentRoutesTest {
    private final UUID appointmentId = UUID.randomUUID();
    private MockMvc mockMvc;
    private AppointmentBillingService billingService;
    private IdempotencyService idempotencyService;

    @BeforeEach
    void setUp() {
        billingService = mock(AppointmentBillingService.class);
        idempotencyService = mock(IdempotencyService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AppointmentController(
                mock(AppointmentService.class), billingService, idempotencyService)).build();
    }

    @Test
    void paymentHistoryRouteReturnsAppointmentPayments() throws Exception {
        UUID collectionId = UUID.randomUUID();
        when(billingService.paymentHistory(appointmentId)).thenReturn(List.of(
                new AppointmentPaymentHistoryResponse(
                        UUID.randomUUID(), collectionId, "RCP-1", null, new BigDecimal("125.00"),
                        "UPI", "UPI-REF-1", "SUCCESS", "Receptionist One",
                        BigDecimal.ZERO, List.of())));

        mockMvc.perform(get("/api/v1/appointments/{id}/payments", appointmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].receiptNumber").value("RCP-1"))
                .andExpect(jsonPath("$.data[0].collectionId").value(collectionId.toString()))
                .andExpect(jsonPath("$.data[0].transactionReference").value("UPI-REF-1"));
    }

    @Test
    void collectionRouteUsesTheIdempotencyKeyAndReturnsCreated() throws Exception {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();
        PatientPaymentRequest request = new PatientPaymentRequest(
                methodId, new BigDecimal("125.00"), "INR", "UPI-REF-1");
        PatientPaymentResponse response = new PatientPaymentResponse(
                paymentId, billId, patientId, methodId, new BigDecimal("125.00"),
                "INR", "SUCCESS", null, "PAY-1", null, null);
        when(idempotencyService.<PatientPaymentResponse>execute(
                eq("attempt-1"),
                eq("APPOINTMENT_PAYMENT:" + appointmentId),
                eq("PATIENT_PAYMENT_CREATE"),
                any(PatientPaymentRequest.class),
                eq(PatientPaymentResponse.class),
                any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/appointments/{id}/payments", appointmentId)
                        .header("Idempotency-Key", "attempt-1")
                        .contentType("application/json")
                        .content("""
                                {
                                  "paymentMethodId": "%s",
                                  "amount": 125.00,
                                  "currencyCode": "INR",
                                  "referenceNumber": "UPI-REF-1"
                                }
                                """.formatted(methodId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(paymentId.toString()));
    }

    @Test
    void mixedCollectionRouteReturnsOneIdempotentCollection() throws Exception {
        UUID methodId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID collectionId = UUID.randomUUID();
        AppointmentMixedPaymentRequest request = new AppointmentMixedPaymentRequest(
                List.of(new AppointmentMixedPaymentRequest.Entry(
                        methodId, new BigDecimal("125.00"), null)),
                "INR");
        AppointmentMixedPaymentResponse response = new AppointmentMixedPaymentResponse(
                collectionId, new BigDecimal("125.00"), List.of(new PatientPaymentResponse(
                        paymentId, UUID.randomUUID(), UUID.randomUUID(), methodId,
                        new BigDecimal("125.00"), "INR", "SUCCESS", null, "PAY-1", null, null)));
        when(idempotencyService.<AppointmentMixedPaymentResponse>execute(
                eq("mixed-attempt-1"),
                eq("APPOINTMENT_MIXED_PAYMENT:" + appointmentId),
                eq("PATIENT_PAYMENT_CREATE"),
                any(AppointmentMixedPaymentRequest.class),
                eq(AppointmentMixedPaymentResponse.class),
                any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/appointments/{id}/payments/mixed", appointmentId)
                        .header("Idempotency-Key", "mixed-attempt-1")
                        .contentType("application/json")
                        .content("""
                                {
                                  "currencyCode": "INR",
                                  "entries": [{
                                    "paymentMethodId": "%s",
                                    "amount": 125.00
                                  }]
                                }
                                """.formatted(methodId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.collectionId").value(collectionId.toString()))
                .andExpect(jsonPath("$.data.payments[0].id").value(paymentId.toString()));
    }
}
