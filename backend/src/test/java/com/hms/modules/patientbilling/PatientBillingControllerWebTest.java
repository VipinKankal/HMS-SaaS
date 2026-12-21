package com.hms.modules.patientbilling;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.exception.GlobalExceptionHandler;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.response.PageResponse;
import com.hms.modules.patientbilling.controller.PatientBillController;
import com.hms.modules.patientbilling.controller.PatientChargeController;
import com.hms.modules.patientbilling.controller.PatientPaymentController;
import com.hms.modules.patientbilling.controller.PatientPaymentWebhookController;
import com.hms.modules.patientbilling.controller.PatientReceiptController;
import com.hms.modules.patientbilling.controller.PatientRefundController;
import com.hms.modules.patientbilling.controller.PaymentMethodController;
import com.hms.modules.patientbilling.controller.RefundMethodController;
import com.hms.modules.patientbilling.controller.PatientFinancialSummaryController;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.request.PatientChargeRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentWebhookRequest;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.request.DirectPatientRefundRequest;
import com.hms.modules.patientbilling.dto.request.PaymentMethodRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.dto.response.PatientChargeResponse;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PaymentMethodResponse;
import com.hms.modules.patientbilling.dto.response.RefundMethodResponse;
import com.hms.modules.patientbilling.dto.response.PatientFinancialSummaryResponse;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.patientbilling.security.PaymentWebhookSignatureVerifier;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.patientbilling.service.PatientChargeService;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.modules.patientbilling.service.PatientPaymentTransactionService;
import com.hms.modules.patientbilling.service.PatientReceiptService;
import com.hms.modules.patientbilling.service.PatientRefundService;
import com.hms.modules.patientbilling.service.PatientReceiptPdfService;
import com.hms.modules.patientbilling.service.PaymentMethodService;
import com.hms.modules.patientbilling.service.RefundMethodService;

@ExtendWith(MockitoExtension.class)
class PatientBillingControllerWebTest {

        @Mock
        private PatientChargeService chargeService;
        @Mock
        private PatientBillService billService;
        @Mock
        private PatientPaymentService paymentService;
        @Mock
        private PatientPaymentTransactionService transactionService;
        @Mock
        private PatientRefundService refundService;
        @Mock
        private PatientReceiptService receiptService;
        @Mock
        private PatientReceiptPdfService receiptPdfService;
        @Mock
        private PaymentMethodService paymentMethodService;
        @Mock
        private RefundMethodService refundMethodService;
        @Mock
        private PaymentWebhookSignatureVerifier signatures;
        @Mock
        private IpdBillingService ipdBillingService;
        @Mock
        private com.hms.common.idempotency.IdempotencyService idempotency;

        private MockMvc mockMvc;
        private jakarta.validation.ValidatorFactory validatorFactory;

        @BeforeEach
        void setUp() {
                validatorFactory = jakarta.validation.Validation.buildDefaultValidatorFactory();
                mockMvc = MockMvcBuilders.standaloneSetup(
                                new PatientChargeController(chargeService),
                                new PatientBillController(billService),
                                new PatientPaymentController(paymentService, transactionService, idempotency),
                                new PatientPaymentWebhookController(paymentService, signatures,
                                                new com.fasterxml.jackson.databind.ObjectMapper(),
                                                validatorFactory.getValidator()),
                                new PatientRefundController(refundService, idempotency, receiptPdfService),
                                new PatientFinancialSummaryController(ipdBillingService),
                                new PatientReceiptController(receiptService, receiptPdfService),
                                new PaymentMethodController(paymentMethodService),
                                new RefundMethodController(refundMethodService))
                                .setControllerAdvice(new GlobalExceptionHandler())
                                .build();
        }

        @AfterEach
        void tearDown() {
                if (validatorFactory != null) {
                        validatorFactory.close();
                }
        }

        private static PatientBillResponse billResponse(BigDecimal grandTotal, String status) {
                return new PatientBillResponse(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                                UUID.randomUUID(), "BL-000001", status, grandTotal, BigDecimal.ZERO,
                                grandTotal, BigDecimal.ZERO, BigDecimal.ZERO, grandTotal,
                                BigDecimal.ZERO, grandTotal, BigDecimal.ZERO, null, List.of(), List.of(), List.of(),
                                Instant.now(), Instant.now());
        }

        @Test
        void chargeCreateReturnsCreatedEnvelope() throws Exception {
                UUID id = UUID.randomUUID();
                when(chargeService.create(any(PatientChargeRequest.class)))
                                .thenReturn(new PatientChargeResponse(id, UUID.randomUUID(), UUID.randomUUID(),
                                                UUID.randomUUID(), UUID.randomUUID(), null, null, new BigDecimal("1"),
                                                new BigDecimal("150.0000"), new BigDecimal("150.0000"), Instant.now(),
                                                "ACTIVE", UUID.randomUUID(), Instant.now(), Instant.now()));

                mockMvc.perform(post("/api/v1/patient-charges")
                                .contentType("application/json")
                                .content("""
                                                {"patientId":"%s","serviceId":"%s","quantity":1}
                                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.id").value(id.toString()))
                                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        }

        @Test
        void chargeListReturnsStandardEnvelope() throws Exception {
                when(chargeService.list(any(), any(), anyInt(), anyInt()))
                                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

                mockMvc.perform(get("/api/v1/patient-charges"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.content").isArray());
        }

        @Test
        void billCreateWithEmptyChargesReturnsValidationError() throws Exception {
                mockMvc.perform(post("/api/v1/patient-bills")
                                .contentType("application/json")
                                .content("""
                                                {"patientId":"%s","chargeIds":[]}
                                                """.formatted(UUID.randomUUID())))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                                .andExpect(jsonPath("$.error.details[0]").value("chargeIds: must not be empty"));
        }

        @Test
        void billCreateReturnsCreatedEnvelope() throws Exception {
                when(billService.create(any(PatientBillCreateRequest.class)))
                                .thenReturn(billResponse(new BigDecimal("1890.0000"), "DRAFT"));

                mockMvc.perform(post("/api/v1/patient-bills")
                                .contentType("application/json")
                                .content("""
                                                {"patientId":"%s","chargeIds":["%s"],"taxRate":5}
                                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.billNumber").value("BL-000001"))
                                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                                .andExpect(jsonPath("$.data.grandTotal").value(1890.0000));
        }

        @Test
        void billIssueReturnsIssuedEnvelope() throws Exception {
                UUID billId = UUID.randomUUID();
                when(billService.issue(billId))
                                .thenReturn(billResponse(new BigDecimal("1000.0000"), "ISSUED"));

                mockMvc.perform(post("/api/v1/patient-bills/{billId}/issue", billId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("ISSUED"));
        }

        @Test
        void billIssueInvalidTransitionReturnsConflict() throws Exception {
                UUID billId = UUID.randomUUID();
                when(billService.issue(billId))
                                .thenThrow(new InvalidStateTransitionException(
                                                "Invalid patient bill status transition"));

                mockMvc.perform(post("/api/v1/patient-bills/{billId}/issue", billId))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("INVALID_STATE_TRANSITION"));
        }

        @Test
        void paymentCreateReturnsCreatedEnvelope() throws Exception {
                UUID paymentId = UUID.randomUUID();
                when(paymentService.create(any(UUID.class), any(PatientPaymentRequest.class)))
                                .thenReturn(new PatientPaymentResponse(paymentId, UUID.randomUUID(), UUID.randomUUID(),
                                                UUID.randomUUID(), new BigDecimal("500.0000"), "INR", "SUCCESS",
                                                Instant.now(), "PAY-000001", Instant.now(), Instant.now()));

                mockMvc.perform(post("/api/v1/patient-bills/{billId}/payments", UUID.randomUUID())
                                .contentType("application/json")
                                .content("""
                                                {"paymentMethodId":"%s","amount":500,"currencyCode":"INR",
                                                 "referenceNumber":"FRONTDESK-1"}
                                                """.formatted(UUID.randomUUID())))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                                .andExpect(jsonPath("$.data.referenceNumber").value("PAY-000001"));
        }

        @Test
        void paymentCreateAcceptsPaymentWithoutEmployeeIdentityFromTheFrontend() throws Exception {
                when(paymentService.create(any(UUID.class), any(PatientPaymentRequest.class)))
                                .thenReturn(new PatientPaymentResponse(UUID.randomUUID(), UUID.randomUUID(),
                                                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("500.0000"),
                                                "INR", "SUCCESS", Instant.now(), "PAY-000001",
                                                Instant.now(), Instant.now()));
                mockMvc.perform(post("/api/v1/patient-bills/{billId}/payments", UUID.randomUUID())
                                .contentType("application/json")
                                .content("""
                                                {"paymentMethodId":"%s","amount":500,"currencyCode":"INR"}
                                                """.formatted(UUID.randomUUID())))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
                verify(paymentService).create(any(UUID.class), any(PatientPaymentRequest.class));
        }

        @Test
        void paymentCreateExceedingOutstandingReturnsConflict() throws Exception {
                when(paymentService.create(any(UUID.class), any(PatientPaymentRequest.class)))
                                .thenThrow(new com.hms.common.exception.ConflictException(
                                                "PATIENT_PAYMENT_EXCEEDS_OUTSTANDING",
                                                "Payment amount cannot exceed the outstanding amount"));

                mockMvc.perform(post("/api/v1/patient-bills/{billId}/payments", UUID.randomUUID())
                                .contentType("application/json")
                                .content("""
                                                {"paymentMethodId":"%s","amount":5000,"currencyCode":"INR",
                                                 "referenceNumber":"PAY-RETRY"}
                                                """.formatted(UUID.randomUUID())))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.error.code").value("PATIENT_PAYMENT_EXCEEDS_OUTSTANDING"));
        }

        @Test
        void paymentWebhookReturnsProcessedEnvelope() throws Exception {
                UUID paymentId = UUID.randomUUID();
                when(paymentService.completeFromGateway(any(PatientPaymentWebhookRequest.class)))
                                .thenReturn(new PatientPaymentResponse(paymentId, UUID.randomUUID(), UUID.randomUUID(),
                                                UUID.randomUUID(), new BigDecimal("250.0000"), null, "SUCCESS",
                                                Instant.now(), "TXN-9", Instant.now(), Instant.now()));

                mockMvc.perform(post("/api/v1/webhooks/payments/patient")
                                .contentType("application/json")
                                .content("""
                                                {"paymentId":"%s","transactionReference":"TXN-9","status":"SUCCESS"}
                                                """.formatted(paymentId)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
        }

        @Test
        void patientFinancialSummaryReturnsDepartmentAndInvoiceData() throws Exception {
                UUID patientId = UUID.randomUUID();
                when(ipdBillingService.patientFinancialSummary(patientId)).thenReturn(
                                new PatientFinancialSummaryResponse(
                                                patientId, new BigDecimal("100"), new BigDecimal("50"),
                                                new BigDecimal("50"), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                                                List.of(new PatientFinancialSummaryResponse.DepartmentTotal(
                                                                "LABORATORY", new BigDecimal("100"),
                                                                new BigDecimal("50"),
                                                                new BigDecimal("50"), BigDecimal.ZERO)),
                                                List.of(new PatientFinancialSummaryResponse.Invoice(
                                                                UUID.randomUUID(), "LAB-0001", "LABORATORY", "ISSUED",
                                                                new BigDecimal("100"), new BigDecimal("50"),
                                                                new BigDecimal("50"), BigDecimal.ZERO)),
                                                List.of()));

                mockMvc.perform(get("/api/v1/patients/{patientId}/financial-summary", patientId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.totalBill").value(100))
                                .andExpect(jsonPath("$.data.departments[0].department").value("LABORATORY"))
                                .andExpect(jsonPath("$.data.invoices[0].billNumber").value("LAB-0001"));
        }

        @Test
        void refundRequestReturnsCreatedEnvelope() throws Exception {
                UUID refundId = UUID.randomUUID();
                when(refundService.request(any(PatientRefundRequest.class)))
                                .thenReturn(new PatientRefundResponse(refundId, UUID.randomUUID(), UUID.randomUUID(),
                                                new BigDecimal("100.0000"), "overpaid", "REQUESTED", UUID.randomUUID(),
                                                null, null, Instant.now(), Instant.now()));

                mockMvc.perform(post("/api/v1/patient-refunds")
                                .contentType("application/json")
                                .content("""
                                                {"patientPaymentId":"%s","refundMethodId":"%s","amount":100}
                                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("REQUESTED"));
        }

        @Test
        void directRefundReturnsProcessedEnvelopeWithPerformer() throws Exception {
                UUID refundId = UUID.randomUUID();
                UUID receptionistId = UUID.randomUUID();

                when(idempotency.executeWithAuthorization(
                                eq("refund-attempt-1"), eq("DIRECT_REFUND"), any(DirectPatientRefundRequest.class),
                                eq(PatientRefundResponse.class), any(Runnable.class),
                                org.mockito.ArgumentMatchers.<java.util.function.Supplier<PatientRefundResponse>>any()))
                                .thenReturn(new PatientRefundResponse(
                                                refundId, UUID.randomUUID(), UUID.randomUUID(),
                                                new BigDecimal("100.0000"), "Duplicate charge", "PROCESSED",
                                                receptionistId, null, Instant.now(), Instant.now(), Instant.now(),
                                                "UPI", new BigDecimal("100.0000"), "UPI-REF", null,
                                                receptionistId, "Demo Receptionist"));

                mockMvc.perform(post("/api/v1/patient-refunds/direct")
                                .header("Idempotency-Key", "refund-attempt-1")
                                .contentType("application/json")
                                .content("""
                                                {"patientPaymentId":"%s","refundMethodId":"%s","amount":100,
                                                 "reason":"Duplicate charge","executionMethod":"UPI",
                                                 "executionReference":"UPI-REF"}
                                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("PROCESSED"))
                                .andExpect(jsonPath("$.data.processedByName").value("Demo Receptionist"));
                verify(idempotency).executeWithAuthorization(
                                eq("refund-attempt-1"), eq("DIRECT_REFUND"), any(DirectPatientRefundRequest.class),
                                eq(PatientRefundResponse.class), any(Runnable.class),
                                org.mockito.ArgumentMatchers.<java.util.function.Supplier<PatientRefundResponse>>any());
        }

        @Test
        void directRefundRequiresAnIdempotencyKey() throws Exception {
                mockMvc.perform(post("/api/v1/patient-refunds/direct")
                                .contentType("application/json")
                                .content("""
                                                {"patientPaymentId":"%s","refundMethodId":"%s","amount":100,
                                                 "executionMethod":"CASH"}
                                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                                .andExpect(status().isBadRequest());
                org.mockito.Mockito.verifyNoInteractions(refundService, idempotency);
        }

        @Test
        void invalidWebhookSignatureNeverCallsPaymentService() throws Exception {
                org.mockito.Mockito
                                .doThrow(new com.hms.common.exception.UnauthorizedException("WEBHOOK_SIGNATURE_INVALID",
                                                "Invalid signature"))
                                .when(signatures).verify(any(byte[].class), org.mockito.ArgumentMatchers.isNull(),
                                                org.mockito.ArgumentMatchers.isNull());
                mockMvc.perform(post("/api/v1/webhooks/payments/patient")
                                .contentType("application/json").content("{}"))
                                .andExpect(status().isUnauthorized());
                org.mockito.Mockito.verifyNoInteractions(paymentService);
        }

        @Test
        void refundApproveReturnsApprovedEnvelope() throws Exception {
                UUID refundId = UUID.randomUUID();
                when(refundService.approve(refundId))
                                .thenReturn(new PatientRefundResponse(refundId, UUID.randomUUID(), UUID.randomUUID(),
                                                new BigDecimal("100.0000"), "overpaid", "APPROVED", UUID.randomUUID(),
                                                UUID.randomUUID(), null, Instant.now(), Instant.now()));

                mockMvc.perform(post("/api/v1/patient-refunds/{refundId}/approve", refundId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("APPROVED"));
        }

        @Test
        void bodylessRefundProcessPreservesLegacyIpdRoute() throws Exception {
                UUID refundId = UUID.randomUUID();
                when(refundService.process(refundId))
                                .thenReturn(new PatientRefundResponse(refundId, UUID.randomUUID(), UUID.randomUUID(),
                                                new BigDecimal("100.0000"), "overpaid", "PROCESSED", UUID.randomUUID(),
                                                UUID.randomUUID(), Instant.now(), Instant.now(), Instant.now()));

                mockMvc.perform(post("/api/v1/patient-refunds/{refundId}/process", refundId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("PROCESSED"));

                verify(refundService).process(refundId);
        }

        @Test
        void consultationRefundReceiptReturnsStructuredReceiptData() throws Exception {
                UUID refundId = UUID.randomUUID();
                when(refundService.receipt(refundId)).thenReturn(new PatientRefundReceiptResponse(
                                refundId, "General Hospital", null, null, null, null, null,
                                "Main Branch", null, null, "RFR-1", "RCP-1", "Patient One", "UHID-1",
                                "APT-1", Instant.now(), Instant.now(), "UPI", "UPI-REF-1",
                                new BigDecimal("25.0000"), "INR", "Duplicate collection", "PROCESSED", "Approver",
                                "Cashier"));

                mockMvc.perform(get("/api/v1/patient-refunds/{refundId}/receipt", refundId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.refundReceiptNumber").value("RFR-1"))
                                .andExpect(jsonPath("$.data.originalReceiptNumber").value("RCP-1"))
                                .andExpect(jsonPath("$.data.refundAmount").value(25.0000));
        }

        @Test
        void consultationRefundReceiptPdfReturnsDownloadHeaders() throws Exception {
                UUID refundId = UUID.randomUUID();
                when(refundService.receipt(refundId)).thenReturn(new PatientRefundReceiptResponse(
                                refundId, "General Hospital", null, null, null, null, null,
                                "Main Branch", null, null, "RFR-2", "RCP-2", "Patient Two", "UHID-2",
                                "APT-2", Instant.now(), Instant.now(), "Cash", null,
                                new BigDecimal("10.0000"), "INR", "Overpayment", "PROCESSED", null, "Cashier"));
                when(receiptPdfService.refund(any()))
                                .thenReturn("%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));

                mockMvc.perform(get("/api/v1/patient-refunds/{refundId}/receipt/pdf", refundId))
                                .andExpect(status().isOk())
                                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                                .content().contentType("application/pdf"))
                                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                                .header().string("Content-Disposition",
                                                                org.hamcrest.Matchers.containsString("RFR-2.pdf")))
                                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                                .content().bytes("%PDF-1.7"
                                                                .getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        }

        @Test
        void receiptsListReturnsStandardEnvelope() throws Exception {
                when(receiptService.list(any(), anyInt(), anyInt()))
                                .thenReturn(PageResponse.of(List.of(), 0, 20, 0, 0));

                mockMvc.perform(get("/api/v1/patient-receipts"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.content").isArray());
        }

        @Test
        void receiptPdfReturnsPdfContentAndReceiptFilename() throws Exception {
                UUID receiptId = UUID.randomUUID();
                when(receiptService.get(receiptId))
                                .thenReturn(new PatientReceiptResponse(receiptId, UUID.randomUUID(), "RCP-000001",
                                                null, Instant.now(), Instant.now()));
                when(receiptPdfService.payment(any()))
                                .thenReturn("%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));

                mockMvc.perform(get("/api/v1/patient-receipts/{receiptId}/pdf", receiptId))
                                .andExpect(status().isOk())
                                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                                .content().contentType("application/pdf"))
                                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                                .header().string("Content-Disposition",
                                                                org.hamcrest.Matchers.containsString("RCP-000001.pdf")))
                                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                                                .content().bytes("%PDF-1.7"
                                                                .getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        }

        @Test
        void paymentMethodCreateWithDuplicateCodeReturnsConflict() throws Exception {
                when(paymentMethodService.create(any(PaymentMethodRequest.class)))
                                .thenThrow(new com.hms.common.exception.ConflictException(
                                                "PAYMENT_METHOD_CODE_CONFLICT",
                                                "A payment method with this code already exists"));

                mockMvc.perform(post("/api/v1/payment-methods")
                                .contentType("application/json")
                                .content("{\"name\":\"Cash\",\"code\":\"CASH\"}"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.error.code").value("PAYMENT_METHOD_CODE_CONFLICT"));
        }

        @Test
        void paymentMethodUpdateReturnsUpdatedEnvelope() throws Exception {
                UUID id = UUID.randomUUID();
                when(paymentMethodService.update(any(UUID.class), any(PaymentMethodRequest.class)))
                                .thenReturn(new PaymentMethodResponse(id, UUID.randomUUID(), "UPI", "UPI", "ACTIVE",
                                                Instant.now(), Instant.now()));

                mockMvc.perform(put("/api/v1/payment-methods/{id}", id)
                                .contentType("application/json")
                                .content("{\"name\":\"UPI\",\"code\":\"UPI\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.code").value("UPI"));
        }

        @Test
        void refundMethodDeleteDeactivates() throws Exception {
                UUID id = UUID.randomUUID();
                when(refundMethodService.delete(id))
                                .thenReturn(new RefundMethodResponse(id, UUID.randomUUID(), "Bank Transfer", "NEFT",
                                                "INACTIVE",
                                                Instant.now(), Instant.now()));

                mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .delete("/api/v1/refund-methods/{id}", id))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        }
}
