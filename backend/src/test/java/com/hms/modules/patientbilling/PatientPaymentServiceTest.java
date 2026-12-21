package com.hms.modules.patientbilling;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentWebhookRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentCollection;
import com.hms.modules.patientbilling.entity.PatientPaymentTransaction;
import com.hms.modules.patientbilling.entity.PatientReceipt;
import com.hms.modules.patientbilling.entity.PaymentMethod;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentCollectionRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentTransactionRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.repository.PaymentMethodRepository;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.entity.User;
@ExtendWith(MockitoExtension.class)
class PatientPaymentServiceTest {
    @Mock private com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy;

    @Mock
    private PatientPaymentRepository repository;
    @Mock
    private PatientPaymentCollectionRepository collectionRepository;
    @Mock
    private PatientBillRepository billRepository;
    @Mock
    private PatientReceiptRepository receiptRepository;
    @Mock
    private PatientPaymentTransactionRepository transactionRepository;
    @Mock
    private PaymentMethodRepository paymentMethodRepository;
    @Mock
    private NumberingService numberingService;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PatientPaymentService service;

    @org.junit.jupiter.api.BeforeEach
    void returnSavedCollections() {
        lenient().when(collectionRepository.save(any(PatientPaymentCollection.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(authorizationService.hasRole("RECEPTIONIST")).thenReturn(true);
    }

    private PatientBill issuedBill(UUID billId, UUID organizationId, BigDecimal grandTotal, BigDecimal outstanding) {
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(UUID.randomUUID());
        bill.setPatientId(UUID.randomUUID());
        bill.setStatus("ISSUED");
        bill.setGrandTotal(grandTotal);
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setOutstandingAmount(outstanding);
        return bill;
    }

    private void authenticateCollector(UUID collectorId, UUID organizationId) {
        User collector = new User();
        collector.setId(collectorId);
        collector.setOrganizationId(organizationId);
        collector.setFirstName("Demo");
        collector.setLastName("Receptionist");
        collector.setEmail("receptionist@example.com");
        when(authorizationService.currentUserId()).thenReturn(collectorId);
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                collectorId, organizationId, null, Set.of("RECEPTIONIST"), Set.of(), 1));
        when(userRepository.findById(collectorId)).thenReturn(Optional.of(collector));
    }

    @Test
    void createRecordsSuccessfulPaymentAndUpdatesBillAndReceipt() {
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();

        PatientBill bill = issuedBill(billId, organizationId, new BigDecimal("1000.0000"), new BigDecimal("1000.0000"));
        PaymentMethod method = new PaymentMethod();
        method.setId(methodId);
        method.setOrganizationId(organizationId);

        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());
        UUID collectorId = UUID.randomUUID();
        authenticateCollector(collectorId, organizationId);
        when(paymentMethodRepository.findById(methodId)).thenReturn(Optional.of(method));
        when(numberingService.next("PATIENT_PAYMENT", organizationId, bill.getBranchId(), "PAY-"))
                .thenReturn("PAY-000001");
        when(numberingService.next("PATIENT_RECEIPT", organizationId, bill.getBranchId(), "RCP-"))
                .thenReturn("RCP-000001");
        when(repository.save(any(PatientPayment.class))).thenAnswer(invocation -> {
            PatientPayment payment = invocation.getArgument(0);
            payment.setId(paymentId);
            return payment;
        });
        when(billRepository.save(any(PatientBill.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientPaymentRequest request = new PatientPaymentRequest(
                methodId, new BigDecimal("500.0000"), "INR", null);
        PatientPaymentResponse response = service.create(billId, request);

        assertThat(response.status()).isEqualTo("SUCCESS");
        assertThat(response.referenceNumber()).isEqualTo("PAY-000001");
        assertThat(response.amount()).isEqualTo(new BigDecimal("500.0000"));
        assertThat(bill.getPaidAmount()).isEqualTo(new BigDecimal("500.0000"));
        assertThat(bill.getOutstandingAmount()).isEqualTo(new BigDecimal("500.0000"));
        org.mockito.ArgumentCaptor<PatientPaymentCollection> collections =
                org.mockito.ArgumentCaptor.forClass(PatientPaymentCollection.class);
        verify(collectionRepository, times(2)).save(collections.capture());
        PatientPaymentCollection savedCollection = collections.getAllValues().getLast();
        assertThat(savedCollection.getId()).isNotNull();
        assertThat(savedCollection.getCollectionType()).isEqualTo("SINGLE");
        assertThat(savedCollection.getTotalAmount()).isEqualTo(new BigDecimal("500.0000"));
        assertThat(savedCollection.getCollectedBy()).isEqualTo(collectorId);
        assertThat(savedCollection.getCollectedByName()).isEqualTo("Demo Receptionist");
        assertThat(savedCollection.getCollectedByRole()).isEqualTo("RECEPTIONIST");
        verify(authorizationService).requirePermission("PATIENT_PAYMENT_CREATE");
        verify(receiptRepository).save(any(PatientReceipt.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsAmountAboveOutstanding() {
        UUID billId = UUID.randomUUID();
        PatientBill bill = issuedBill(billId, UUID.randomUUID(),
                new BigDecimal("1000.0000"), new BigDecimal("300.0000"));
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());

        PatientPaymentRequest request = new PatientPaymentRequest(
                UUID.randomUUID(), new BigDecimal("500.0000"), "INR", null);

        assertThatThrownBy(() -> service.create(billId, request))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(PatientPayment.class));
    }

    @Test
    void createRejectsMissingCollectionCurrencyBeforeWriting() {
        UUID billId = UUID.randomUUID();
        PatientBill bill = issuedBill(billId, UUID.randomUUID(), BigDecimal.TEN, BigDecimal.TEN);
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());

        assertThatThrownBy(() -> service.create(billId,
                new PatientPaymentRequest(UUID.randomUUID(), BigDecimal.ONE, null, null)))
                .isInstanceOf(com.hms.common.exception.BusinessValidationException.class)
                .hasMessageContaining("currency");
        verify(repository, never()).save(any(PatientPayment.class));
        verify(collectionRepository, never()).save(any(PatientPaymentCollection.class));
    }

    @Test
    void createRejectsBillNotIssued() {
        UUID billId = UUID.randomUUID();
        PatientBill bill = new PatientBill();
        bill.setId(billId);
        bill.setOrganizationId(UUID.randomUUID());
        bill.setStatus("DRAFT");
        bill.setBranchId(UUID.randomUUID());
        bill.setGrandTotal(new BigDecimal("1000.0000"));
        bill.setOutstandingAmount(new BigDecimal("1000.0000"));
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());

        PatientPaymentRequest request = new PatientPaymentRequest(
                UUID.randomUUID(), new BigDecimal("100.0000"), "INR", null);

        assertThatThrownBy(() -> service.create(billId, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("issued");
        verify(repository, never()).save(any(PatientPayment.class));
    }

    @Test
    void createRequiresPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException(
                "ACCESS_DENIED", "Missing required permission: PATIENT_PAYMENT_CREATE"))
                .when(authorizationService).requirePermission("PATIENT_PAYMENT_CREATE");

        PatientPaymentRequest request = new PatientPaymentRequest(
                UUID.randomUUID(), new BigDecimal("10.0000"), "INR", null);

        assertThatThrownBy(() -> service.create(UUID.randomUUID(), request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        verify(repository, never()).save(any(PatientPayment.class));
    }

    @Test
    void webhookCompletesPendingPaymentIdempotently() {
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID collectionId = UUID.randomUUID();

        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        payment.setPatientId(UUID.randomUUID());
        payment.setAmount(new BigDecimal("250.0000"));
        payment.setStatus("PENDING");
        payment.setPatientPaymentCollectionId(collectionId);

        PatientPaymentCollection collection = new PatientPaymentCollection();
        collection.setId(collectionId);
        collection.setCollectionType("SINGLE");
        collection.setTotalAmount(BigDecimal.ZERO);
        when(collectionRepository.findForUpdate(collectionId)).thenReturn(Optional.of(collection));

        PatientBill bill = issuedBill(billId, organizationId, new BigDecimal("250.0000"), new BigDecimal("250.0000"));

        when(repository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(repository.save(any(PatientPayment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        PatientPaymentTransaction attempt = new PatientPaymentTransaction();
        attempt.setPatientPaymentId(paymentId);
        attempt.setAmount(payment.getAmount());
        attempt.setStatus("PENDING");
        when(transactionRepository.findByReferenceForUpdate("TXN-1")).thenReturn(Optional.of(attempt));
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(billRepository.save(any(PatientBill.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientPaymentWebhookRequest request = new PatientPaymentWebhookRequest(
                paymentId, "TXN-1", "SUCCESS", "00", "REQ-1");
        PatientPaymentResponse response = service.completeFromGateway(request);

        assertThat(response.status()).isEqualTo("SUCCESS");
        assertThat(response.paidAt()).isNotNull();
        assertThat(bill.getPaidAmount()).isEqualTo(new BigDecimal("250.0000"));
        assertThat(bill.getOutstandingAmount()).isEqualByComparingTo("0");
        service.completeFromGateway(request);
        verify(receiptRepository).save(any(PatientReceipt.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void multipleMixedTendersShareOneParentAndAccumulateExactTotal() {
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID methodId = UUID.randomUUID();
        UUID collectionId = UUID.randomUUID();
        PatientBill bill = issuedBill(
                billId, organizationId, new BigDecimal("1000.0000"), new BigDecimal("1000.0000"));
        PaymentMethod method = new PaymentMethod();
        method.setId(methodId);
        method.setOrganizationId(organizationId);
        java.util.concurrent.atomic.AtomicReference<PatientPaymentCollection> storedCollection =
                new java.util.concurrent.atomic.AtomicReference<>();
        authenticateCollector(UUID.randomUUID(), organizationId);

        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(authorizationService.requireBranchId()).thenReturn(bill.getBranchId());
        when(paymentMethodRepository.findById(methodId)).thenReturn(Optional.of(method));
        when(numberingService.next("PATIENT_PAYMENT", organizationId, bill.getBranchId(), "PAY-"))
                .thenReturn("PAY-000001", "PAY-000002");
        when(numberingService.next("PATIENT_RECEIPT", organizationId, bill.getBranchId(), "RCP-"))
                .thenReturn("RCP-000001", "RCP-000002");
        when(collectionRepository.findForUpdate(collectionId)).thenAnswer(invocation ->
                Optional.ofNullable(storedCollection.get()));
        when(collectionRepository.save(any(PatientPaymentCollection.class))).thenAnswer(invocation -> {
            PatientPaymentCollection collection = invocation.getArgument(0);
            storedCollection.set(collection);
            return collection;
        });
        when(repository.save(any(PatientPayment.class))).thenAnswer(invocation -> {
            PatientPayment payment = invocation.getArgument(0);
            payment.setId(UUID.randomUUID());
            return payment;
        });
        when(billRepository.save(any(PatientBill.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(billId, new PatientPaymentRequest(
                methodId, new BigDecimal("200.0000"), "INR", null), collectionId);
        service.create(billId, new PatientPaymentRequest(
                methodId, new BigDecimal("100.0000"), "INR", null), collectionId);

        assertThat(storedCollection.get().getCollectionType()).isEqualTo("MIXED");
        assertThat(storedCollection.get().getTotalAmount()).isEqualTo(new BigDecimal("300.0000"));
        assertThat(storedCollection.get().getCollectedByRole()).isEqualTo("RECEPTIONIST");
        org.mockito.ArgumentCaptor<PatientPayment> payments =
                org.mockito.ArgumentCaptor.forClass(PatientPayment.class);
        verify(repository, times(2)).save(payments.capture());
        assertThat(payments.getAllValues())
                .allSatisfy(payment -> {
                    assertThat(payment.getPatientPaymentCollectionId()).isEqualTo(collectionId);
                    assertThat(payment.getMixedCollectionId()).isEqualTo(collectionId);
                });
    }

    @Test
    void webhookReturnsCurrentStateWhenAlreadySuccessful() {
        UUID paymentId = UUID.randomUUID();
        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(UUID.randomUUID());
        payment.setPatientId(UUID.randomUUID());
        payment.setAmount(new BigDecimal("250.0000"));
        payment.setStatus("SUCCESS");
        when(repository.findForUpdate(paymentId)).thenReturn(Optional.of(payment));
        PatientPaymentTransaction attempt = new PatientPaymentTransaction();
        attempt.setPatientPaymentId(paymentId);
        when(transactionRepository.findByReferenceForUpdate("TXN-1")).thenReturn(Optional.of(attempt));

        PatientPaymentWebhookRequest request = new PatientPaymentWebhookRequest(
                paymentId, "TXN-1", "SUCCESS", "00", null);
        PatientPaymentResponse response = service.completeFromGateway(request);

        assertThat(response.status()).isEqualTo("SUCCESS");
        verify(repository, never()).save(any(PatientPayment.class));
        verify(billRepository, never()).save(any(PatientBill.class));
    }

    @Test
    void getThrowsWhenPaymentNotFound() {
        UUID paymentId = UUID.randomUUID();
        when(repository.findById(paymentId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(paymentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createRejectsAnotherBranchBeforeRecordingPayment() {
        UUID billId = UUID.randomUUID();
        PatientBill bill = issuedBill(billId, UUID.randomUUID(), BigDecimal.TEN, BigDecimal.TEN);
        when(billRepository.findForUpdate(billId)).thenReturn(Optional.of(bill));
        when(authorizationService.requireBranchId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.create(billId,
                new PatientPaymentRequest(UUID.randomUUID(), BigDecimal.ONE, "INR", null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void readsRequirePaymentViewPermission() {
        doThrow(new com.hms.common.exception.AuthorizationException("ACCESS_DENIED", "Permission required"))
                .when(authorizationService).requirePermission("PATIENT_PAYMENT_VIEW");
        assertThatThrownBy(() -> service.list(null, null, 0, 20)).isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        assertThatThrownBy(() -> service.listByBill(UUID.randomUUID())).isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        assertThatThrownBy(() -> service.get(UUID.randomUUID())).isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        org.mockito.Mockito.verifyNoInteractions(repository, billRepository);
    }
}
