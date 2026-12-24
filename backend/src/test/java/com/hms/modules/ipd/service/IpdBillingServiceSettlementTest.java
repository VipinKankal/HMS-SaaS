package com.hms.modules.ipd.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.entity.PatientReceipt;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.security.AuthorizationService;

@ExtendWith(MockitoExtension.class)
class IpdBillingServiceSettlementTest {

    @Mock
    private JdbcTemplate jdbc;
    @Mock
    private AuthorizationService auth;
    @Mock
    private AuditService audit;
    @Mock
    private tools.jackson.databind.ObjectMapper json;
    @Mock
    private com.hms.modules.ipdpackage.service.IpdPackageAccommodation packageAccommodation;
    @Mock
    private IpdBillingIdentities identities;
    @Mock
    private PatientBillService patientBills;
    @Mock
    private PatientPaymentService patientPayments;
    @Mock
    private PatientReceiptRepository patientReceipts;
    @Mock
    private IpdBillingService billingService;
    @Mock
    private IpdPricingService pricing;

    private IpdBillingService service;

    @BeforeEach
    void setUpService() {
        service = new IpdBillingService(jdbc, auth, audit, json, packageAccommodation,
                identities, patientBills, patientPayments, patientReceipts);
    }

    @Test
    void fullyPaidVerifiedBillingIsCleared() {
        var result = IpdBillingService.summarizeSettlement(
                amount("100.00"), amount("100.00"), BigDecimal.ZERO,
                "VERIFIED", true, true, List.of());

        assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_CLEARED");
        assertThat(result.settlementStatus()).isEqualTo("SETTLED");
        assertThat(result.settled()).isTrue();
    }

    @Test
    void outstandingBalanceRemainsPending() {
        var result = IpdBillingService.summarizeSettlement(
                amount("100.00"), amount("60.00"), amount("40.00"),
                "VERIFIED", true, true, List.of());

        assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_PENDING");
        assertThat(result.settlementStatus()).isEqualTo("PENDING");
        assertThat(result.settled()).isFalse();
    }

    @Test
    void failedReversedAndUnverifiedPaymentsCannotClearBilling() {
        for (String paymentStatus : List.of("FAILED", "REVERSED", "UNVERIFIED")) {
            var result = IpdBillingService.summarizeSettlement(
                    amount("100.00"), amount("100.00"), BigDecimal.ZERO,
                    paymentStatus, true, true, List.of());

            assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_NOT_CLEARED");
            assertThat(result.settled()).isFalse();
        }
    }

    @Test
    void pendingPaymentOrRefundCannotClearBilling() {
        var result = IpdBillingService.summarizeSettlement(
                amount("100.00"), amount("100.00"), BigDecimal.ZERO,
                "PENDING", true, true, List.of());

        assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_NOT_CLEARED");
        assertThat(result.settlementStatus()).isEqualTo("NOT_CLEARED");
        assertThat(result.settled()).isFalse();
    }

    @Test
    void unpaidLaboratoryInvoiceBlocksPatientWideDischargeSettlement() {
        var due = IpdBillingService.summarizePatientWideSettlement(
                List.of(patientInvoice("LAB-0001", "LABORATORY", "100", "0", "0", "0", "100")),
                new java.util.ArrayList<>());
        var settlement = IpdBillingService.summarizeSettlement(
                amount("100"), due.paid(), due.outstanding(), "VERIFIED", true, true, List.of());

        assertThat(settlement.settled()).isFalse();
        assertThat(due.dueInvoices()).containsExactly(
                new com.hms.modules.ipd.dto.response.DischargeInvoiceBalance(
                        UUID.fromString("00000000-0000-0000-0000-000000000001"),
                        "LAB-0001", "LABORATORY", amount("100")));
        assertThat(due.departments().getFirst().department()).isEqualTo("LABORATORY");
    }

    @Test
    void paidRadiologyInvoiceDoesNotBlockPatientWideDischargeSettlement() {
        var due = IpdBillingService.summarizePatientWideSettlement(
                List.of(patientInvoice("RAD-0001", "RADIOLOGY", "250", "250", "0", "0", "0")),
                new java.util.ArrayList<>());
        var settlement = IpdBillingService.summarizeSettlement(
                amount("100"), due.paid(), due.outstanding(), "VERIFIED", true, true, List.of());

        assertThat(settlement.settled()).isTrue();
        assertThat(due.dueInvoices()).isEmpty();
        assertThat(due.departments().getFirst().paidAmount()).isEqualByComparingTo("250");
    }

    @Test
    void patientFinancialSummarySupportsOutpatientWithoutAdmissionAndSeparatesTotals() {
        UUID patientId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        org.mockito.Mockito.when(auth.requireOrganizationId()).thenReturn(organizationId);
        org.mockito.Mockito.when(auth.requireBranchId()).thenReturn(branchId);
        org.mockito.Mockito.when(jdbc.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", patientId)))
                .thenReturn(List.of(patientInvoice(
                        invoiceId, "LAB-0002", "LABORATORY", "100", "50", "10", "5", "65")));
        org.mockito.Mockito.when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenReturn(amount("10"));
        org.mockito.Mockito.when(jdbc.queryForMap(anyString(), any(Object[].class)))
                .thenReturn(Map.of("advance_received", amount("40"), "unapplied_advance", amount("15")));

        var summary = service.patientFinancialSummary(patientId);

        assertThat(summary.patientId()).isEqualTo(patientId);
        assertThat(summary.totalBill()).isEqualByComparingTo("100");
        assertThat(summary.totalPaid()).isEqualByComparingTo("40");
        assertThat(summary.outstandingDue()).isEqualByComparingTo("65");
        assertThat(summary.refund()).isEqualByComparingTo("10");
        assertThat(summary.advanceReceived()).isEqualByComparingTo("40");
        assertThat(summary.unappliedAdvance()).isEqualByComparingTo("15");
        assertThat(summary.departments()).singleElement().satisfies(department -> {
            assertThat(department.department()).isEqualTo("LABORATORY");
            assertThat(department.billedAmount()).isEqualByComparingTo("100");
            assertThat(department.paidAmount()).isEqualByComparingTo("40");
            assertThat(department.outstandingAmount()).isEqualByComparingTo("65");
            assertThat(department.refundAmount()).isEqualByComparingTo("10");
        });
        assertThat(summary.invoices()).singleElement().satisfies(invoice -> {
            assertThat(invoice.invoiceId()).isEqualTo(invoiceId);
            assertThat(invoice.billNumber()).isEqualTo("LAB-0002");
            assertThat(invoice.department()).isEqualTo("LABORATORY");
        });
        assertThat(summary.reconciliationDiscrepancies()).isEmpty();
    }

    private static Map<String, Object> patientInvoice(
            String billNumber, String department, String total, String paid,
            String refunded, String adjustment, String outstanding) {
        return patientInvoice(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                billNumber, department, total, paid, refunded, adjustment, outstanding);
    }

    private static Map<String, Object> patientInvoice(
            UUID invoiceId, String billNumber, String department, String total, String paid,
            String refunded, String adjustment, String outstanding) {
        return Map.of(
                "id", invoiceId,
                "bill_number", billNumber,
                "department", department,
                "grand_total", amount(total),
                "ledger_paid", amount(paid),
                "ledger_refunded", amount(refunded),
                "adjustments", amount(adjustment),
                "outstanding_amount", amount(outstanding));
    }

    @Test
    void bedStayRatesUseDeltasFromCumulativeAmountAndDurationSnapshots() {
        UUID oldAssignmentId = UUID.randomUUID();
        UUID newAssignmentId = UUID.randomUUID();
        List<Map<String, Object>> rows = List.of(
                Map.of(
                        "calculation",
                        "{\"cycle\":{\"number\":1,\"allocations\":["
                                + "{\"assignmentId\":\"" + oldAssignmentId + "\",\"amount\":60.00,\"seconds\":43200},"
                                + "{\"assignmentId\":\"" + newAssignmentId + "\",\"amount\":40.00,\"seconds\":43200}]}}",
                        "gross_amount", amount("100.00")),
                Map.of(
                        "calculation",
                        "{\"cycle\":{\"number\":1,\"allocations\":["
                                + "{\"assignmentId\":\"" + oldAssignmentId + "\",\"amount\":80.00,\"seconds\":57600},"
                                + "{\"assignmentId\":\"" + newAssignmentId + "\",\"amount\":40.00,\"seconds\":43200}]}}",
                        "gross_amount", amount("20.00")));

        Map<UUID, BigDecimal> rates = IpdBillingService.calculatePostedBedStayRates(
                rows, new tools.jackson.databind.ObjectMapper());

        assertThat(rates.get(oldAssignmentId)).isEqualByComparingTo("120.0000");
        assertThat(rates.get(newAssignmentId)).isEqualByComparingTo("80.0000");
    }

    @Test
    void bedStayRatesAcceptBaseChargeBeforeAccrualSnapshotAndRejectRealMismatch() {
        UUID assignmentId = UUID.randomUUID();
        List<Map<String, Object>> rows = List.of(
                Map.of(
                        "calculation",
                        "{\"cycle\":{\"number\":5,\"allocations\":["
                                + "{\"assignmentId\":\"" + assignmentId + "\",\"amount\":417.8465,\"seconds\":18060}]}}",
                        "gross_amount", amount("417.8465")),
                Map.of(
                        "calculation",
                        "{\"cycle\":{\"number\":5,\"allocations\":["
                                + "{\"assignmentId\":\"" + assignmentId + "\",\"amount\":1999.0000,\"seconds\":86400}]}}",
                        "gross_amount", amount("1581.1535")));

        Map<UUID, BigDecimal> rates = IpdBillingService.calculatePostedBedStayRates(
                rows, new tools.jackson.databind.ObjectMapper());

        assertThat(rates).containsEntry(assignmentId, amount("1999.0000"));

        List<Map<String, Object>> mismatchedRows = List.of(Map.of(
                "calculation",
                "{\"cycle\":{\"number\":1,\"allocations\":["
                        + "{\"assignmentId\":\"" + assignmentId + "\",\"amount\":100.00,\"seconds\":86400}]}}",
                "gross_amount", amount("99.99")));
        assertThatThrownBy(() -> IpdBillingService.calculatePostedBedStayRates(
                mismatchedRows, new tools.jackson.databind.ObjectMapper()))
                .isInstanceOfSatisfying(BusinessValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("IPD_BILLING_REVIEW_REQUIRED");
                    assertThat(exception).hasMessage(
                            "Posted charge does not match its bed allocation; financial review is required");
                });
    }

    @Test
    void bedStayRatesUseSavedAssignmentRateUntilPostTransferChargesExist() {
        UUID admissionId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID assignmentId = UUID.randomUUID();
        org.mockito.Mockito.when(auth.hasRole("HOSPITAL_OWNER")).thenReturn(true);
        org.mockito.Mockito.when(auth.requireOrganizationId()).thenReturn(organizationId);
        org.mockito.Mockito.when(jdbc.queryForList(
                argThat(sql -> sql != null && sql.contains("from admissions where id=?")),
                any(Object[].class))).thenReturn(List.of(Map.of("branch_id", UUID.randomUUID())));
        org.mockito.Mockito.when(jdbc.queryForList(
                argThat(sql -> sql != null && sql.contains("from ipd_charge_sources")),
                any(Object[].class))).thenReturn(List.of());
        org.mockito.Mockito.when(jdbc.queryForList(
                argThat(sql -> sql != null && sql.contains("from bed_assignments")),
                any(Object[].class))).thenReturn(List.of(Map.of(
                        "id", assignmentId,
                        "ipd_daily_tariff", amount("2400.00"))));

        Map<UUID, BigDecimal> rates = service.bedStayRates(admissionId);

        assertThat(rates).containsEntry(assignmentId, amount("2400.00"));
        verify(jdbc).queryForList(argThat(sql -> sql != null
                && sql.contains("case when s.source_key like '%:SETTLEMENT' then 2")
                && sql.contains("when s.source_key like '%:ACCRUAL:%' then 1 else 0 end")),
                any(Object[].class));
    }

    @Test
    void paymentStatusRequiresVerifiedPaymentAndRecognizesGatewayFailuresAndRefunds() {
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, false, false)), "INR"))
                .isEqualTo("VERIFIED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("PENDING", true, false, false)), "INR"))
                .isEqualTo("FAILED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, true, false)), "INR"))
                .isEqualTo("REVERSED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, false, true)), "INR"))
                .isEqualTo("REFUNDED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, false, false)), null))
                .isEqualTo("UNVERIFIED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("PENDING", false, false, false)), "INR"))
                .isEqualTo("PENDING");
    }

    @Test
    void payLaterIssuesBillWithoutPaymentOrReceipt() {
        Fixture fixture = stubAdmissionBilling();

        var result = service.postAdmission(fixture.admission(),
                snapshot(), paymentRequest("PAY_LATER", null, null, null));

        assertThat(result.billingStatus()).isEqualTo("BILLED");
        assertThat(result.billId()).isEqualTo(fixture.billId());
        assertThat(result.billNumber()).isEqualTo("BL-000001");
        assertThat(result.paidAmount()).isEqualByComparingTo("0");
        assertThat(result.outstandingAmount()).isEqualByComparingTo("1000.00");
        assertThat(result.paymentStatus()).isEqualTo("UNPAID");
        assertThat(result.receiptId()).isNull();
        assertThat(result.receiptNumber()).isNull();
        assertThat(result.financialReviewRequired()).isFalse();
        verify(patientPayments, never()).create(any(), any(PatientPaymentRequest.class));
        verify(patientReceipts, never()).findByPatientPaymentId(any());
    }

    @Test
    void payNowVerifiesPersistedReceiptAndReturnsActualBillValues() {
        Fixture fixture = stubAdmissionBilling();

        var result = service.postAdmission(fixture.admission(), snapshot(),
                paymentRequest("PAY_NOW", fixture.paymentMethodId(), amount("400.00"), null));

        assertThat(result.billingStatus()).isEqualTo("BILLED");
        assertThat(result.paidAmount()).isEqualByComparingTo("400.00");
        assertThat(result.outstandingAmount()).isEqualByComparingTo("600.00");
        assertThat(result.paymentStatus()).isEqualTo("SUCCESS");
        assertThat(result.receiptId()).isEqualTo(fixture.receiptId());
        assertThat(result.receiptNumber()).isEqualTo("RCP-000001");
        verify(patientReceipts).findByPatientPaymentId(fixture.paymentId());
    }

    @Test
    void payNowFailsWhenReceiptWasNotPersisted() {
        Fixture fixture = stubAdmissionBilling();
        lenient().when(patientReceipts.findByPatientPaymentId(fixture.paymentId())).thenReturn(List.of());

        assertThatThrownBy(() -> service.postAdmission(fixture.admission(), snapshot(),
                paymentRequest("PAY_NOW", fixture.paymentMethodId(), amount("400.00"), null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("without generating its receipt");
    }

    @Test
    void payNowDoesNotFallBackToEstimatedDepositAmount() {
        Fixture fixture = stubAdmissionBilling();

        assertThatThrownBy(() -> service.postAdmission(fixture.admission(), snapshot(),
                paymentRequest("PAY_NOW", fixture.paymentMethodId(), null, amount("400.00"))))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("amount received");
        verify(patientPayments, never()).create(any(), any(PatientPaymentRequest.class));
    }

    @Test
    void missingAdmissionTariffRequiresReviewForNormalAdmissionWithoutBedRequest() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Admission admission = admission(UUID.randomUUID(), organizationId, branchId, UUID.randomUUID());
        IpdTariffSnapshots snapshots = new IpdTariffSnapshots(pricing, jdbc, billingService);
        lenient().when(pricing.resolve(organizationId, "IPD_DEPOSIT", organizationId, branchId,
                admission.getAdmittedAt())).thenReturn(null);
        lenient().when(pricing.resolve(organizationId, "IPD_ADMISSION", organizationId, branchId,
                admission.getAdmittedAt())).thenReturn(null);
        lenient().when(jdbc.queryForObject(anyString(), org.mockito.ArgumentMatchers.eq(Boolean.class),
                any(Object[].class))).thenReturn(false);

        var result = snapshots.admission(admission);

        assertThat(result).isEqualTo(IpdBillingService.AdmissionBillingResult.pendingReview());
        verify(billingService, never()).postAdmission(any(Admission.class), anyMap(), any());
    }

    @Test
    void missingAdmissionTariffRequiresReviewForEmergencyAdmissionWithoutBedRequest() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Admission admission = admission(UUID.randomUUID(), organizationId, branchId, UUID.randomUUID());
        IpdTariffSnapshots snapshots = new IpdTariffSnapshots(pricing, jdbc, billingService);
        lenient().when(pricing.resolve(organizationId, "IPD_DEPOSIT", organizationId, branchId,
                admission.getAdmittedAt())).thenReturn(null);
        lenient().when(pricing.resolve(organizationId, "IPD_ADMISSION", organizationId, branchId,
                admission.getAdmittedAt())).thenReturn(null);
        lenient().when(jdbc.queryForObject(anyString(), org.mockito.ArgumentMatchers.eq(Boolean.class),
                any(Object[].class))).thenReturn(true);

        var result = snapshots.admission(admission);

        assertThat(result).isEqualTo(IpdBillingService.AdmissionBillingResult.pendingReview());
        verify(billingService, never()).postAdmission(any(Admission.class), anyMap(), any());
    }

    @Test
    void missingDepositDoesNotBlockAdmissionBilling() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Admission admission = admission(UUID.randomUUID(), organizationId, branchId, UUID.randomUUID());
        IpdTariffSnapshots snapshots = new IpdTariffSnapshots(pricing, jdbc, billingService);
        lenient().when(pricing.resolve(organizationId, "IPD_DEPOSIT", organizationId, branchId,
                admission.getAdmittedAt())).thenReturn(null);
        lenient().when(pricing.resolve(organizationId, "IPD_ADMISSION", organizationId, branchId,
                admission.getAdmittedAt())).thenReturn(new IpdPricingService.Effective(
                        UUID.randomUUID(), amount("1000.00"), "INR", branchId,
                        Instant.now(), "IPD_ADMISSION", UUID.randomUUID(), UUID.randomUUID()));
        lenient().when(jdbc.queryForMap(anyString(), any(Object[].class)))
                .thenReturn(snapshot());
        lenient().when(billingService.postAdmission(any(Admission.class), anyMap(), isNull()))
                .thenReturn(IpdBillingService.AdmissionBillingResult.billed(UUID.randomUUID(),
                        "BL-000001", amount("1000.00"), BigDecimal.ZERO, amount("1000.00")));

        var result = snapshots.admission(admission);

        assertThat(result.billingStatus()).isEqualTo("BILLED");
        verify(billingService).postAdmission(any(Admission.class), anyMap(), isNull());
        verify(jdbc, never()).update(
                argThat(sql -> sql != null && sql.contains("ipd_admission_deposit_requirements")),
                any(Object[].class));
    }

    private Fixture stubAdmissionBilling() {
        UUID admissionId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Map<String, Object> row = new HashMap<>();
        row.put("organization_id", organizationId);
        row.put("branch_id", branchId);
        row.put("patient_id", patientId);
        row.put("admitted_at", Timestamp.from(Instant.now()));
        lenient().when(auth.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(auth.requireBranchId()).thenReturn(branchId);
        lenient().when(auth.currentUserId()).thenReturn(UUID.randomUUID());
        lenient().when(identities.require(organizationId, branchId, "ADMISSION")).thenReturn(UUID.randomUUID());
        lenient().when(json.writeValueAsString(any())).thenReturn("{}");
        lenient().when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        lenient().when(jdbc.queryForList(
                argThat(sql -> sql != null && sql.contains("from admissions where id=?")),
                any(Object[].class))).thenReturn(List.of(row));
        lenient().when(jdbc.queryForList(
                argThat(sql -> sql != null && sql.contains("s.source_key=?")),
                any(Object[].class))).thenReturn(List.of());
        lenient().when(jdbc.queryForList(
                argThat(sql -> sql != null && sql.contains("source_key='ADMISSION'")),
                any(Object[].class))).thenReturn(List.of());
        lenient().when(patientBills.create(any(PatientBillCreateRequest.class)))
                .thenReturn(bill(billId, amount("1000.00"), BigDecimal.ZERO));
        lenient().when(patientBills.issue(billId))
                .thenReturn(bill(billId, amount("1000.00"), BigDecimal.ZERO));
        Map<String, Object> settled = new HashMap<>();
        settled.put("bill_number", "BL-000001");
        settled.put("grand_total", amount("1000.00"));
        settled.put("paid_amount", amount("400.00"));
        settled.put("outstanding_amount", amount("600.00"));
        lenient().when(jdbc.queryForMap(
                argThat(sql -> sql != null && sql.contains("from patient_bills where id=?")),
                any(Object[].class))).thenReturn(settled);
        lenient().when(patientPayments.create(any(), any(PatientPaymentRequest.class)))
                .thenReturn(new PatientPaymentResponse(paymentId, billId, patientId, paymentMethodId,
                        amount("400.00"), "INR", "SUCCESS", Instant.now(), "PAY-000001",
                        Instant.now(), Instant.now()));
        PatientReceipt receipt = org.mockito.Mockito.mock(PatientReceipt.class);
        lenient().when(receipt.getId()).thenReturn(receiptId);
        lenient().when(receipt.getReceiptNumber()).thenReturn("RCP-000001");
        lenient().when(patientReceipts.findByPatientPaymentId(paymentId)).thenReturn(List.of(receipt));
        return new Fixture(admission(admissionId, organizationId, branchId, patientId), billId,
                paymentId, receiptId, paymentMethodId);
    }

    private static Admission admission(UUID id, UUID organizationId, UUID branchId, UUID patientId) {
        Admission admission = new Admission();
        admission.setId(id);
        admission.setOrganizationId(organizationId);
        admission.setBranchId(branchId);
        admission.setPatientId(patientId);
        admission.setAdmittedAt(Instant.now());
        return admission;
    }

    private static Map<String, Object> snapshot() {
        return Map.of("amount", amount("1000.00"), "currency_code", "INR");
    }

    private static PatientBillResponse bill(UUID billId, BigDecimal grandTotal, BigDecimal paidAmount) {
        return new PatientBillResponse(billId, null, null, null, "BL-000001", "ISSUED",
                null, null, null, null, null, grandTotal, paidAmount,
                grandTotal.subtract(paidAmount), BigDecimal.ZERO, null,
                List.of(), List.of(), List.of(), null, null);
    }

    private static AdmissionRequest paymentRequest(String choice, UUID methodId,
            BigDecimal amountReceived, BigDecimal estimatedDepositAmount) {
        return new AdmissionRequest(UUID.randomUUID(), null, "ELECTIVE", null, null, "Observation",
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, estimatedDepositAmount, null, null, null, null,
                choice, methodId, amountReceived);
    }

    private record Fixture(Admission admission, UUID billId, UUID paymentId,
                           UUID receiptId, UUID paymentMethodId) { }

    private static Map<String, Object> payment(
            String status, boolean failedTransaction, boolean reversedTransaction, boolean processedRefund) {
        Map<String, Object> record = new HashMap<>();
        record.put("status", status);
        record.put("amount", amount("100.00"));
        record.put("paid_at", Timestamp.from(Instant.now()));
        record.put("currency_code", "INR");
        record.put("has_failed_transaction", failedTransaction);
        record.put("has_reversed_transaction", reversedTransaction);
        record.put("has_unknown_transaction", false);
        record.put("has_pending_refund", false);
        record.put("has_processed_refund", processedRefund);
        record.put("has_unknown_refund", false);
        return record;
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}
