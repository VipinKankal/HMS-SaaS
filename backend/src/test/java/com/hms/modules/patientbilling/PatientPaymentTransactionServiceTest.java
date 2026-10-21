package com.hms.modules.patientbilling;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

    @Test
    void createRecordsPendingTransactionForPayment() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();

        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        payment.setPatientId(UUID.randomUUID());
        payment.setAmount(new BigDecimal("250.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);

        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));
        when(repository.save(any(PatientPaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PatientPaymentTransactionRequest request = new PatientPaymentTransactionRequest(
                "RAZORPAY", "REQ-77", "TXN-77", new BigDecimal("250.0000"));
        PatientPaymentTransactionResponse response = service.create(paymentId, request);

        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.gatewayName()).isEqualTo("RAZORPAY");
        assertThat(response.transactionReference()).isEqualTo("TXN-77");
        assertThat(response.initiatedAt()).isNotNull();
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsAmountAbovePaymentAmount() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();

        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        payment.setPatientId(UUID.randomUUID());
        payment.setAmount(new BigDecimal("100.0000"));
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());

        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(billRepository.findById(billId)).thenReturn(Optional.of(bill));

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