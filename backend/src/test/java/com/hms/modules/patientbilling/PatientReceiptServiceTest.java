package com.hms.modules.patientbilling;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentCollection;
import com.hms.modules.patientbilling.entity.PatientReceipt;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentCollectionRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.service.PatientReceiptService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientReceiptServiceTest {

    @Mock private PatientReceiptRepository receipts;
    @Mock private PatientPaymentRepository payments;
    @Mock private PatientPaymentCollectionRepository collections;
    @Mock private PatientBillRepository bills;
    @Mock private AuthorizationService authorization;
    @Mock private JdbcTemplate jdbc;

    private PatientReceiptService service;

    @BeforeEach
    void setUp() {
        service = new PatientReceiptService(receipts, payments, collections, bills, authorization, jdbc);
    }

    @Test
    void receiptLookupRequiresExistingPaymentViewPermission() {
        UUID receiptId = UUID.randomUUID();
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing payment view permission"))
                .when(authorization).requirePermission("PATIENT_PAYMENT_VIEW");

        assertThatThrownBy(() -> service.get(receiptId)).isInstanceOf(AuthorizationException.class);
        verify(receipts, never()).findById(receiptId);
    }

    @Test
    void receiptLookupDeniesDifferentOrganization() {
        UUID receiptId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID billOrganization = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        PatientReceipt receipt = new PatientReceipt();
        receipt.setId(receiptId);
        receipt.setPatientPaymentId(paymentId);
        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        PatientBill bill = bill(billId, billOrganization, branchId);

        when(receipts.findById(receiptId)).thenReturn(Optional.of(receipt));
        when(payments.findById(paymentId)).thenReturn(Optional.of(payment));
        when(bills.findById(billId)).thenReturn(Optional.of(bill));
        doThrow(new AuthorizationException("ORGANIZATION_ACCESS_DENIED", "Wrong organization"))
                .when(authorization).requireOrganizationMatch(billOrganization);

        assertThatThrownBy(() -> service.get(receiptId)).isInstanceOf(AuthorizationException.class);
        verify(jdbc, never()).query(org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<Object>>any(),
                org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @Test
    void receiptLookupHidesDifferentBranchWithinSameOrganization() {
        UUID receiptId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID billBranch = UUID.randomUUID();
        PatientReceipt receipt = new PatientReceipt();
        receipt.setId(receiptId);
        receipt.setPatientPaymentId(paymentId);
        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        PatientBill bill = bill(billId, organizationId, billBranch);

        when(receipts.findById(receiptId)).thenReturn(Optional.of(receipt));
        when(payments.findById(paymentId)).thenReturn(Optional.of(payment));
        when(bills.findById(billId)).thenReturn(Optional.of(bill));
        when(authorization.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.get(receiptId)).isInstanceOf(ResourceNotFoundException.class);
        verify(jdbc, never()).query(org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<Object>>any(),
                org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @Test
    void consolidatedReceiptRequiresPaymentViewPermission() {
        UUID collectionId = UUID.randomUUID();
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing payment view permission"))
                .when(authorization).requirePermission("PATIENT_PAYMENT_VIEW");

        assertThatThrownBy(() -> service.getCollectionReceipt(collectionId))
                .isInstanceOf(AuthorizationException.class);
        verify(collections, never()).findById(collectionId);
    }

    @Test
    void consolidatedReceiptHidesDifferentBranchWithinSameOrganization() {
        UUID collectionId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        PatientPaymentCollection collection = new PatientPaymentCollection();
        collection.setId(collectionId);
        collection.setCollectionType("MIXED");
        collection.setOrganizationId(organizationId);
        collection.setBranchId(UUID.randomUUID());
        when(collections.findById(collectionId)).thenReturn(Optional.of(collection));
        when(authorization.requireBranchId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.getCollectionReceipt(collectionId))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(payments, never()).findFirstByPatientPaymentCollectionIdAndStatusInOrderByPaidAtAscCreatedAtAsc(
                org.mockito.ArgumentMatchers.eq(collectionId), org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void individualAndConsolidatedReceiptLookupsReturnTheCorrectTenderSet() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID collectionId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();
        PatientPaymentCollection collection = new PatientPaymentCollection();
        collection.setId(collectionId);
        collection.setCollectionType("MIXED");
        collection.setOrganizationId(organizationId);
        collection.setBranchId(branchId);
        collection.setPatientBillId(billId);
        collection.setPatientId(patientId);
        collection.setCurrencyCode("INR");
        collection.setTotalAmount(new BigDecimal("300.0000"));
        collection.setCollectedAt(java.time.Instant.now());
        PatientPayment payment = new PatientPayment();
        payment.setId(paymentId);
        payment.setPatientBillId(billId);
        PatientReceipt receipt = new PatientReceipt();
        receipt.setId(receiptId);
        receipt.setPatientPaymentId(paymentId);

        when(collections.findById(collectionId)).thenReturn(Optional.of(collection));
        when(payments.findFirstByPatientPaymentCollectionIdAndStatusInOrderByPaidAtAscCreatedAtAsc(
                collectionId, List.of("SUCCESS", "COMPLETED"))).thenReturn(Optional.of(payment));
        when(payments.findById(paymentId)).thenReturn(Optional.of(payment));
        when(receipts.findByPatientPaymentId(paymentId)).thenReturn(List.of(receipt));
        when(bills.findById(billId)).thenReturn(Optional.of(bill(billId, organizationId, branchId)));
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        stubReceiptQueries(receiptId, paymentId, collectionId, billId, patientId);

        var individual = service.getByPayment(paymentId);
        var consolidated = service.getCollectionReceipt(collectionId);

        org.assertj.core.api.Assertions.assertThat(individual.tenders())
                .singleElement()
                .extracting(tender -> tender.paymentMethod())
                .isEqualTo("Cash");
        org.assertj.core.api.Assertions.assertThat(individual.collectionTotal()).isEqualByComparingTo("200.0000");
        org.assertj.core.api.Assertions.assertThat(consolidated.collectionId()).isEqualTo(collectionId);
        org.assertj.core.api.Assertions.assertThat(consolidated.tenders()).hasSize(2);
        org.assertj.core.api.Assertions.assertThat(consolidated.tenders())
                .extracting(tender -> tender.paymentMethod())
                .containsExactly("Cash", "UPI");
        org.assertj.core.api.Assertions.assertThat(consolidated.collectionTotal()).isEqualByComparingTo("300.0000");
    }

    private void stubReceiptQueries(
            UUID receiptId, UUID paymentId, UUID collectionId, UUID billId, UUID patientId) throws Exception {
        ResultSet receiptRow = mock(ResultSet.class);
        Map<String, UUID> receiptIds = Map.of(
                "id", receiptId,
                "patient_payment_id", paymentId,
                "collection_id", collectionId,
                "bill_id", billId,
                "patient_id", patientId);
        when(receiptRow.getObject(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(UUID.class)))
                .thenAnswer(invocation -> receiptIds.get(invocation.getArgument(0)));
        when(receiptRow.getString(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> Map.of(
                        "receipt_number", "RCP-CASH",
                        "hospital_name", "General Hospital",
                        "branch_name", "Main Branch",
                        "patient_name", "Patient One",
                        "patient_uhid", "UHID-1",
                        "appointment_number", "APT-1",
                        "currency_code", "INR",
                        "payment_method", "Cash",
                        "branch_timezone", "Asia/Kolkata")
                        .get(invocation.getArgument(0)));
        when(receiptRow.getBigDecimal(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> Map.of(
                        "consultation_fee", new BigDecimal("500.0000"),
                        "amount_received", new BigDecimal("200.0000"),
                        "remaining_balance", new BigDecimal("300.0000"))
                        .get(invocation.getArgument(0)));

        List<ResultSet> tenderRows = new ArrayList<>();
        tenderRows.add(tenderRow(UUID.randomUUID(), "RCP-CASH", "Cash",
                new BigDecimal("200.0000"), new BigDecimal("300.0000")));
        tenderRows.add(tenderRow(UUID.randomUUID(), "RCP-UPI", "UPI",
                new BigDecimal("100.0000"), new BigDecimal("200.0000")));
        org.mockito.stubbing.Answer<List<Object>> rowAnswer = invocation -> {
                    String sql = invocation.getArgument(0);
                    RowMapper<Object> mapper = invocation.getArgument(1);
                    if (sql.contains("select r.id, r.patient_payment_id")) {
                        return List.of(mapper.mapRow(receiptRow, 0));
                    }
                    int count = sql.contains("p.patient_payment_collection_id = ?") ? 2 : 1;
                    List<Object> mapped = new ArrayList<>();
                    for (int index = 0; index < count; index++) {
                        mapped.add(mapper.mapRow(tenderRows.get(index), index));
                    }
                    return mapped;
                };
        doAnswer(rowAnswer).when(jdbc).query(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
        doAnswer(rowAnswer).when(jdbc).query(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    private static ResultSet tenderRow(
            UUID paymentId, String receiptNumber, String method, BigDecimal amount, BigDecimal remaining)
            throws Exception {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getObject("payment_id", UUID.class)).thenReturn(paymentId);
        when(resultSet.getString("receipt_number")).thenReturn(receiptNumber);
        when(resultSet.getString("payment_method")).thenReturn(method);
        when(resultSet.getString("transaction_reference")).thenReturn(null);
        when(resultSet.getString("status")).thenReturn("SUCCESS");
        when(resultSet.getBigDecimal("amount")).thenReturn(amount);
        when(resultSet.getBigDecimal("remaining_balance_snapshot")).thenReturn(remaining);
        return resultSet;
    }

    private static PatientBill bill(UUID id, UUID organizationId, UUID branchId) {
        PatientBill bill = new PatientBill();
        bill.setId(id);
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        return bill;
    }
}
