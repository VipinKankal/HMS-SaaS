package com.hms.modules.patientbilling;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentTransactionRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentTransactionResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentTransaction;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentTransactionRepository;
import com.hms.modules.patientbilling.service.PatientPaymentTransactionService;
@ExtendWith(MockitoExtension.class)
class PatientPaymentTransactionServiceTest {

    @Mock
    private PatientPaymentTransactionRepository repository;
    @Mock
    private PatientPaymentRepository paymentRepository;
    @Mock
    private PatientBillRepository billRepository;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private PatientPaymentTransactionService service;

    private PatientPayment scopedPayment(UUID paymentId, UUID billId) {
        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        payment.setPatientId(UUID.randomUUID());
        payment.setAmount(new BigDecimal("250.0000"));
        return payment;
    }

    private PatientBill scopedBill(UUID billId, UUID organizationId, UUID branchId) {
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        return bill;
    }

    private void stubPaymentScope(PatientPayment payment, PatientBill bill) {
        when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));
        when(billRepository.findById(bill.getId())).thenReturn(Optional.of(bill));
    }

    @Test
    void createRecordsPendingTransactionForPayment() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        PatientBill bill = scopedBill(billId, organizationId, branchId);
        stubPaymentScope(payment, bill);
        when(authorizationService.requireBranchId()).thenReturn(branchId);
        when(repository.save(any(PatientPaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PatientPaymentTransactionRequest request = new PatientPaymentTransactionRequest(
                "RAZORPAY", "REQ-77", "TXN-77", new BigDecimal("250.0000"));
        PatientPaymentTransactionResponse response = service.create(paymentId, request);

        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.gatewayName()).isEqualTo("RAZORPAY");
        assertThat(response.transactionReference()).isEqualTo("TXN-77");
        assertThat(response.initiatedAt()).isNotNull();
        verify(authorizationService).requirePermission("PATIENT_PAYMENT_CREATE");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void listReturnsTransactionsForAuthorizedSameBranchPayment() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        PatientBill bill = scopedBill(billId, UUID.randomUUID(), UUID.randomUUID());
        stubPaymentScope(payment, bill);
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());
        PatientPaymentTransaction transaction = new PatientPaymentTransaction();
        transaction.setPatientPaymentId(paymentId);
        transaction.setGatewayName("RAZORPAY");
        transaction.setTransactionReference("TXN-77");
        transaction.setAmount(new BigDecimal("250.0000"));
        transaction.setStatus("PENDING");
        when(repository.findByPatientPaymentId(paymentId)).thenReturn(List.of(transaction));

        assertThat(service.listByPayment(paymentId))
                .singleElement()
                .satisfies(response -> {
                    assertThat(response.gatewayName()).isEqualTo("RAZORPAY");
                    assertThat(response.transactionReference()).isEqualTo("TXN-77");
                    assertThat(response.status()).isEqualTo("PENDING");
                });

        verify(authorizationService).requirePermission("PATIENT_PAYMENT_VIEW");
        verify(repository).findByPatientPaymentId(paymentId);
    }

    @Test
    void listRequiresPaymentViewPermissionBeforeLoadingPayment() {
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: PATIENT_PAYMENT_VIEW"))
                .when(authorizationService).requirePermission("PATIENT_PAYMENT_VIEW");
        UUID paymentId = UUID.randomUUID();

        assertThatThrownBy(() -> service.listByPayment(paymentId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);

        verify(paymentRepository, never()).findById(paymentId);
        verify(repository, never()).findByPatientPaymentId(paymentId);
    }

    @Test
    void listRejectsPaymentFromAnotherBranchBeforeLoadingTransactions() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        PatientBill bill = scopedBill(billId, UUID.randomUUID(), UUID.randomUUID());
        stubPaymentScope(payment, bill);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.listByPayment(paymentId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, never()).findByPatientPaymentId(paymentId);
    }

    @Test
    void listRejectsPaymentFromAnotherOrganizationBeforeLoadingTransactions() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        PatientBill bill = scopedBill(billId, organizationId, UUID.randomUUID());
        stubPaymentScope(payment, bill);
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ORGANIZATION_ACCESS_DENIED", "Resource belongs to a different organization"))
                .when(authorizationService).requireOrganizationMatch(organizationId);

        assertThatThrownBy(() -> service.listByPayment(paymentId))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);

        verify(repository, never()).findByPatientPaymentId(paymentId);
    }

    @Test
    void createRejectsPaymentFromAnotherBranch() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        PatientBill bill = scopedBill(billId, UUID.randomUUID(), UUID.randomUUID());
        stubPaymentScope(payment, bill);
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        PatientPaymentTransactionRequest request = new PatientPaymentTransactionRequest(
                "RAZORPAY", null, "TXN-77", null);

        assertThatThrownBy(() -> service.create(paymentId, request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, never()).save(any(PatientPaymentTransaction.class));
    }

    @Test
    void createRejectsPaymentFromAnotherOrganization() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        PatientBill bill = scopedBill(billId, organizationId, UUID.randomUUID());
        stubPaymentScope(payment, bill);
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ORGANIZATION_ACCESS_DENIED", "Resource belongs to a different organization"))
                .when(authorizationService).requireOrganizationMatch(organizationId);
        PatientPaymentTransactionRequest request = new PatientPaymentTransactionRequest(
                "RAZORPAY", null, "TXN-77", null);

        assertThatThrownBy(() -> service.create(paymentId, request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);

        verify(repository, never()).save(any(PatientPaymentTransaction.class));
    }

    @Test
    void createRejectsAmountAbovePaymentAmount() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        PatientPayment payment = scopedPayment(paymentId, billId);
        payment.setAmount(new BigDecimal("100.0000"));
        PatientBill bill = scopedBill(billId, UUID.randomUUID(), UUID.randomUUID());
        stubPaymentScope(payment, bill);
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());

        PatientPaymentTransactionRequest request = new PatientPaymentTransactionRequest(
                "RAZORPAY", null, null, new BigDecimal("200.0000"));

        assertThatThrownBy(() -> service.create(paymentId, request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createThrowsWhenPaymentNotFound() {
        UUID paymentId = UUID.randomUUID();
        when(paymentRepository.findById(paymentId)).thenReturn(Optional.empty());

        PatientPaymentTransactionRequest request = new PatientPaymentTransactionRequest(
                "RAZORPAY", null, null, null);

        assertThatThrownBy(() -> service.create(paymentId, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}