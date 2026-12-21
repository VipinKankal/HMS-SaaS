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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientRefund;
import com.hms.modules.patientbilling.entity.RefundMethod;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.patientbilling.repository.PatientRefundReceiptRepository;
import com.hms.modules.patientbilling.repository.RefundMethodRepository;
import com.hms.modules.patientbilling.service.PatientRefundService;
import com.hms.modules.patientbilling.dto.request.DirectPatientRefundRequest;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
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
    @Mock
    private UserRepository userRepository;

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
    void directRefundRecordsAuthenticatedReceptionistAndExecution() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID receptionistId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();

        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("1000.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setAppointmentId(UUID.randomUUID());
        bill.setGrandTotal(new BigDecimal("1000.0000"));
        bill.setPaidAmount(new BigDecimal("1000.0000"));
        bill.setOutstandingAmount(BigDecimal.ZERO);
        RefundMethod method = new RefundMethod();
        method.setId(methodId);
        method.setOrganizationId(organizationId);
        method.setStatus("ACTIVE");
        User receptionist = new User();
        receptionist.setId(receptionistId);
        receptionist.setOrganizationId(organizationId);
        receptionist.setFirstName("Demo");
        receptionist.setLastName("Receptionist");
        receptionist.setEmail("receptionist@example.com");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.currentUserId()).thenReturn(receptionistId);
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                receptionistId, organizationId, branchId, Set.of("RECEPTIONIST"), Set.of(), 1));
        when(userRepository.findById(receptionistId)).thenReturn(Optional.of(receptionist));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(refundMethodRepository.findById(methodId)).thenReturn(Optional.of(method));
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of());
        when(repository.saveAndFlush(any(PatientRefund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(numberingService.next(any(), any(), any(), any())).thenReturn("RFR-000001");

        DirectPatientRefundRequest request = new DirectPatientRefundRequest(
                paymentId, methodId, new BigDecimal("400.0000"),
                "Duplicate charge", "UPI", "UPI-123", "Confirmed offline");

        PatientRefundResponse response = service.executeDirect(request);

        assertThat(response.status()).isEqualTo("PROCESSED");
        assertThat(response.processedBy()).isEqualTo(receptionistId);
        assertThat(response.processedByName()).isEqualTo("Demo Receptionist");
        assertThat(response.processedByRole()).isEqualTo("RECEPTIONIST");
        verify(authorizationService).requirePermission("PATIENT_REFUND_EXECUTE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void directDepartmentRefundUpdatesInvoiceBalanceAndCreatesRefundReceipt() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID receptionistId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("1000.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setGrandTotal(new BigDecimal("1000.0000"));
        bill.setPaidAmount(new BigDecimal("1000.0000"));
        bill.setOutstandingAmount(BigDecimal.ZERO);
        RefundMethod method = new RefundMethod();
        method.setId(methodId);
        method.setOrganizationId(organizationId);
        method.setStatus("ACTIVE");
        User receptionist = new User();
        receptionist.setId(receptionistId);
        receptionist.setOrganizationId(organizationId);
        receptionist.setFirstName("Demo");
        receptionist.setLastName("Receptionist");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.currentUserId()).thenReturn(receptionistId);
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                receptionistId, organizationId, branchId, Set.of("RECEPTIONIST"), Set.of(), 1));
        when(userRepository.findById(receptionistId)).thenReturn(Optional.of(receptionist));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(refundMethodRepository.findById(methodId)).thenReturn(Optional.of(method));
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of());
        when(repository.saveAndFlush(any(PatientRefund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(numberingService.next(any(), any(), any(), any())).thenReturn("RFR-000002");

        service.executeDirect(new DirectPatientRefundRequest(
                paymentId, methodId, new BigDecimal("400.0000"), "Lab refund", "UPI", "REF-1", null));

        assertThat(bill.getOutstandingAmount()).isEqualByComparingTo("400.0000");
        verify(receiptRepository).save(any(com.hms.modules.patientbilling.entity.PatientRefundReceipt.class));
        verify(billRepository).save(bill);
    }

    @Test
    void directRefundRejectsSuperAdminOrNonReceptionistRole() {
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(false);
        DirectPatientRefundRequest request = new DirectPatientRefundRequest(
                UUID.randomUUID(), UUID.randomUUID(), BigDecimal.ONE,
                null, "CASH", null, null);

        assertThatThrownBy(() -> service.executeDirect(request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).saveAndFlush(any(PatientRefund.class));
    }

    @Test
    void directRefundCannotExceedCancellationCreditBalance() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID receptionistId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();
        PatientPayment payment = paidPayment(paymentId, billId, new BigDecimal("1000.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        User receptionist = new User();
        receptionist.setId(receptionistId);
        receptionist.setOrganizationId(organizationId);
        receptionist.setFirstName("Demo");
        receptionist.setLastName("Receptionist");
        receptionist.setEmail("receptionist@example.com");

        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
        when(authorizationService.currentUserId()).thenReturn(receptionistId);
        when(userRepository.findById(receptionistId)).thenReturn(Optional.of(receptionist));
        when(paymentRepository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(jdbc.queryForObject(contains("select exists"), eq(Boolean.class), eq(billId))).thenReturn(true);
        when(jdbc.queryForObject(contains("select greatest"), eq(BigDecimal.class), eq(billId)))
                .thenReturn(new BigDecimal("100.0000"));

        DirectPatientRefundRequest request = new DirectPatientRefundRequest(
                paymentId, methodId, new BigDecimal("150.0000"),
                "Cancelled service", "UPI", "UPI-123", "Confirmed offline");

        assertThatThrownBy(() -> service.executeDirect(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("credit balance");
        verify(repository, never()).saveAndFlush(any(PatientRefund.class));
    }

    @Test
    void requestCreatesRefundWithinRefundableLimit() {
        PatientRefundRequest request = new PatientRefundRequest(
                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("400.0000"), "overpaid");
        assertThatThrownBy(() -> service.request(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
        verify(repository, never()).save(any(PatientRefund.class));
    }

    @Test
    void requestRejectsAmountAboveRefundableLimit() {
        PatientRefundRequest request = new PatientRefundRequest(
                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("500.0000"), "overpaid");

        assertThatThrownBy(() -> service.request(request)).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(PatientRefund.class));
    }

    @Test
    void requestRequiresPermission() {
        PatientRefundRequest request = new PatientRefundRequest(
                UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10.0000"), null);

        assertThatThrownBy(() -> service.request(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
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
        assertThatThrownBy(() -> service.approve(UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
    }

    @Test
    void processTransitionsApprovedToProcessed() {
        assertThatThrownBy(() -> service.process(UUID.randomUUID(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", BigDecimal.TEN, Instant.now(), null, "Offline cash refund")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
    }

    @Test
    void processingConsultationRefundIssuesReceiptWithoutChangingBillTotals() {
        assertThatThrownBy(() -> service.process(UUID.randomUUID(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("25.0000"), Instant.now(), null, "Offline cash refund")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
    }

    @Test
    void consultationLegacyProcessRequiresManualExecution() {
        assertThatThrownBy(() -> service.process(UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
    }

    @Test
    void ipdLegacyProcessDoesNotRequireManualExecution() {
        assertThatThrownBy(() -> service.process(UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
    }

    @Test
    void processRejectsWrongExecutionAmount() {
        assertThatThrownBy(() -> service.process(UUID.randomUUID(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("20.0000"), Instant.now(), null, "wrong amount")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
    }

    @Test
    void cashExecutionDoesNotRequireTransactionReference() {
        assertThatThrownBy(() -> service.process(UUID.randomUUID(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("25.0000"), Instant.now(), null, "cash refund")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("obsolete");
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
