package com.hms.modules.patientbilling;

import com.hms.modules.patientbilling.policy.PatientRefundStatusTransitionPolicy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientRefund;
import com.hms.modules.patientbilling.entity.PatientRefundReceipt;
import com.hms.modules.patientbilling.entity.RefundMethod;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.patientbilling.repository.PatientRefundReceiptRepository;
import com.hms.modules.patientbilling.repository.RefundMethodRepository;
import com.hms.modules.patientbilling.service.PatientRefundService;
import com.hms.modules.opd.service.NumberingService;
import org.springframework.jdbc.core.JdbcTemplate;
@ExtendWith(MockitoExtension.class)
class PatientRefundServiceTest {
    @Mock private com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy;

    private final UUID branchId = UUID.randomUUID();

    @org.junit.jupiter.api.BeforeEach
    void branchContext() {
        org.mockito.Mockito.lenient().when(authorizationService.requireBranchId()).thenReturn(branchId);
    }

    @Mock
    private PatientRefundRepository repository;
    @Mock
    private PatientPaymentRepository paymentRepository;
    @Mock
    private PatientBillRepository billRepository;
    @Mock
    private PatientRefundReceiptRepository receiptRepository;
    @Mock
    private RefundMethodRepository refundMethodRepository;
    @Mock
    private PatientRefundStatusTransitionPolicy transitionPolicy;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;
    @Mock
    private NumberingService numberingService;
    @Mock
    private JdbcTemplate jdbc;

    @InjectMocks
    private PatientRefundService service;

    private PatientPayment paidPayment(UUID paymentId, UUID billId, BigDecimal amount) {
        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        payment.setPatientId(UUID.randomUUID());
        payment.setAmount(amount);
        payment.setStatus("SUCCESS");
        return payment;
    }

    @Test
    void requestCreatesRefundWithinRefundableLimit() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();

        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("1000.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());
        RefundMethod method = new RefundMethod();
        method.setId(methodId);
        method.setOrganizationId(organizationId);
        method.setStatus("ACTIVE");

        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(refundMethodRepository.findById(methodId)).thenReturn(Optional.of(method));
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of());
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());
        when(repository.save(any(PatientRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientRefundRequest request = new PatientRefundRequest(paymentId, methodId, new BigDecimal("400.0000"), "overpaid");
        PatientRefundResponse response = service.request(request);

        assertThat(response.amount()).isEqualTo(new BigDecimal("400.0000"));
        assertThat(response.status()).isEqualTo("REQUESTED");
        assertThat(response.requestedBy()).isNotNull();
        verify(authorizationService).requirePermission("PATIENT_REFUND_REQUEST");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void requestRejectsAmountAboveRefundableLimit() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();

        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("1000.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        RefundMethod method = new RefundMethod();
        method.setId(methodId);
        method.setOrganizationId(organizationId);
        method.setStatus("ACTIVE");

        PatientRefund committed = new PatientRefund();
        committed.setId(UUID.randomUUID());
        committed.setPatientPaymentId(paymentId);
        committed.setAmount(new BigDecimal("600.0000"));
        committed.setStatus("APPROVED");

        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(refundMethodRepository.findById(methodId)).thenReturn(Optional.of(method));
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of(committed));

        PatientRefundRequest request = new PatientRefundRequest(
                paymentId, methodId, new BigDecimal("500.0000"), "overpaid");

        assertThatThrownBy(() -> service.request(request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(PatientRefund.class));
    }

    @Test
    void requestRequiresPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing a required permission"))
                .when(authorizationService).requireAnyPermission(
                        "PATIENT_REFUND_REQUEST", "PATIENT_REFUND_NON_CONSULTATION_REQUEST");

        PatientRefundRequest request = new PatientRefundRequest(
                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10.0000"), null);

        assertThatThrownBy(() -> service.request(request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).save(any(PatientRefund.class));
    }

    @Test
    void consultationRefundReportRequiresReadPermissionBeforeQuerying() {
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: PATIENT_REFUND_VIEW"))
                .when(authorizationService).requirePermission("PATIENT_REFUND_VIEW");

        assertThatThrownBy(() -> service.consultationReport(0, 50))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verifyNoInteractions(jdbc);
    }

    @Test
    void idempotencyPreauthorizationUsesNonConsultationPermissionForLegacyBill() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientPayment payment = paidPayment(paymentId, billId, BigDecimal.TEN);
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setBranchId(branchId);
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));

        service.authorizeRequest(new PatientRefundRequest(paymentId, UUID.randomUUID(), BigDecimal.ONE, null));

        verify(authorizationService).requirePermission("PATIENT_REFUND_NON_CONSULTATION_REQUEST");
    }

    @Test
    void processingPreauthorizationUsesNonConsultationPermissionForLegacyBill() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        PatientPayment payment = paidPayment(paymentId, billId, BigDecimal.TEN);
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setBranchId(branchId);
        when(repository.findById(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));

        service.authorizeProcessing(refundId);

        verify(authorizationService).requirePermission("PATIENT_REFUND_NON_CONSULTATION_PROCESS");
    }

    @Test
    void approveTransitionsRequestedToApproved() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("REQUESTED");
        refund.setAmount(BigDecimal.TEN);
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());

        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(repository.save(any(PatientRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        PatientRefundResponse response = service.approve(refundId);

        assertThat(response.status()).isEqualTo("APPROVED");
        assertThat(response.approvedBy()).isNotNull();
        var savedRefund = org.mockito.ArgumentCaptor.forClass(PatientRefund.class);
        verify(repository).save(savedRefund.capture());
        assertThat(savedRefund.getValue().getApprovedAt()).isNotNull();
        verify(authorizationService).requirePermission("PATIENT_REFUND_APPROVE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void processTransitionsApprovedToProcessed() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("APPROVED");
        refund.setAmount(BigDecimal.TEN);
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());

        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(repository.saveAndFlush(any(PatientRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientRefundResponse response = service.process(refundId, new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                "CASH", BigDecimal.TEN, Instant.now(), null, "Offline cash refund"));

        assertThat(response.status()).isEqualTo("PROCESSED");
        assertThat(response.processedAt()).isNotNull();
        verify(authorizationService).requirePermission("PATIENT_REFUND_PROCESS");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void processingConsultationRefundIssuesReceiptWithoutChangingBillTotals() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        BigDecimal originalPaid = new BigDecimal("100.0000");
        BigDecimal originalOutstanding = new BigDecimal("0.0000");

        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("APPROVED");
        refund.setAmount(new BigDecimal("25.0000"));
        PatientPayment payment = paidPayment(paymentId, billId, originalPaid);
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());
        bill.setPaidAmount(originalPaid);
        bill.setOutstandingAmount(originalOutstanding);
        PatientRefundReceipt receipt = new PatientRefundReceipt();

        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of(refund));
        when(repository.saveAndFlush(any(PatientRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(numberingService.next("PATIENT_REFUND_RECEIPT", organizationId, branchId, "RFR-"))
                .thenReturn("RFR-1");
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());
        when(receiptRepository.save(any(PatientRefundReceipt.class))).thenAnswer(invocation -> {
            PatientRefundReceipt saved = invocation.getArgument(0);
            receipt.setPatientRefundId(saved.getPatientRefundId());
            receipt.setReceiptNumber(saved.getReceiptNumber());
            return saved;
        });

        when(ipdPolicy.isIpdBill(billId)).thenReturn(false);

        PatientRefundResponse response = service.process(refundId, new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                "CASH", new BigDecimal("25.0000"), Instant.now(), null, "Offline cash refund"));

        assertThat(response.status()).isEqualTo("PROCESSED");
        assertThat(bill.getPaidAmount()).isEqualByComparingTo(originalPaid);
        assertThat(bill.getOutstandingAmount()).isEqualByComparingTo(originalOutstanding);
        assertThat(receipt.getPatientRefundId()).isEqualTo(refundId);
        assertThat(receipt.getReceiptNumber()).isEqualTo("RFR-1");
        verify(receiptRepository).save(any(PatientRefundReceipt.class));
    }

    @Test
    void consultationLegacyProcessRequiresManualExecution() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("APPROVED");
        refund.setAmount(BigDecimal.TEN);
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());
        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(ipdPolicy.isIpdBill(billId)).thenReturn(false);
        assertThatThrownBy(() -> service.process(refundId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Manual execution");
        verify(repository, never()).save(any(PatientRefund.class));
    }

    @Test
    void ipdLegacyProcessDoesNotRequireManualExecution() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("APPROVED");
        refund.setAmount(BigDecimal.TEN);
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setBranchId(branchId);
        bill.setOutstandingAmount(new BigDecimal("50.0000"));
        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(ipdPolicy.isIpdBill(billId)).thenReturn(true);
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(repository.save(any(PatientRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        assertThat(service.process(refundId).status()).isEqualTo("PROCESSED");
        assertThat(bill.getOutstandingAmount()).isEqualByComparingTo("60.0000");
    }

    @Test
    void processRejectsWrongExecutionAmount() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("APPROVED");
        refund.setAmount(new BigDecimal("25.0000"));
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setBranchId(branchId);
        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        assertThatThrownBy(() -> service.process(refundId,
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("20.0000"), Instant.now(), null, "wrong amount")))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(PatientRefund.class));
    }

    @Test
    void cashExecutionDoesNotRequireTransactionReference() {
        UUID refundId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setPatientPaymentId(paymentId);
        refund.setStatus("APPROVED");
        refund.setAmount(new BigDecimal("25.0000"));
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());
        when(repository.findForUpdate(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of(refund));
        when(repository.saveAndFlush(any(PatientRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(ipdPolicy.isIpdBill(billId)).thenReturn(false);
        assertThat(service.process(refundId,
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("25.0000"), Instant.now(), null, "cash refund"))
                .status()).isEqualTo("PROCESSED");
    }

    @Test
    void refundReceiptIsUnavailableBeforeSuccessfulProcessing() {
        UUID refundId = UUID.randomUUID();
        PatientRefund refund = new PatientRefund();
        refund.setId(refundId);
        refund.setStatus("APPROVED");
        when(repository.findById(refundId)).thenReturn(Optional.of(refund));

        assertThatThrownBy(() -> service.receipt(refundId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("only after processing");
        verify(paymentRepository, never()).findById(any());
        verify(receiptRepository, never()).findByPatientRefundId(any());
    }

    @Test
    void getThrowsWhenRefundNotFound() {
        UUID refundId = UUID.randomUUID();
        when(repository.findById(refundId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(refundId)).isInstanceOf(ResourceNotFoundException.class);
    }
}
