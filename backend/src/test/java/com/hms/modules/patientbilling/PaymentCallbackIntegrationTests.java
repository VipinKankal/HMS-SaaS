package com.hms.modules.patientbilling;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.ArrayList;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

import com.hms.common.exception.ConflictException;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentWebhookRequest;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.modules.patientbilling.service.PatientRefundService;
import com.hms.modules.appointment.service.AppointmentBillingService;
import com.hms.testing.PostgresTestDatabase;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class PaymentCallbackIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired PatientPaymentService payments;
    @Autowired PatientRefundService refunds;
    @Autowired AppointmentBillingService appointmentBilling;
    @Autowired com.hms.common.idempotency.IdempotencyService idempotency;
    private final UUID staffId = UUID.randomUUID();

    @org.junit.jupiter.api.AfterEach void clearIdentity() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    private record Fixture(
            UUID bill, UUID payment, UUID organization, UUID branch, String reference) {
        PatientPaymentWebhookRequest callback(String status) {
            return new PatientPaymentWebhookRequest(payment, reference, status, "00", "request");
        }
    }

    private record MixedConsultationFixture(
                UUID appointment,
                UUID bill,
                UUID organization,
                UUID branch,
                UUID collection,
                List<UUID> payments,
                List<UUID> receipts,
                List<String> receiptNumbers,
                UUID refundMethod) {
        }

    private MixedConsultationFixture mixedConsultationFixture() {
            UUID organization = UUID.randomUUID();
            UUID branch = UUID.randomUUID();
            UUID patient = UUID.randomUUID();
            UUID appointment = UUID.randomUUID();
            UUID bill = UUID.randomUUID();
            UUID collection = UUID.randomUUID();
            UUID firstPayment = UUID.randomUUID();
            UUID secondPayment = UUID.randomUUID();
            UUID firstReceipt = UUID.randomUUID();
            UUID secondReceipt = UUID.randomUUID();
            UUID refundMethod = UUID.randomUUID();
            String firstReceiptNumber = "RCP-MIX-" + UUID.randomUUID();
            String secondReceiptNumber = "RCP-MIX-" + UUID.randomUUID();
            Timestamp now = Timestamp.from(Instant.now());

            jdbc.update("""
                    INSERT INTO organizations(id, name, code, slug, email, timezone, currency_code,
                        status, created_at, updated_at)
                    VALUES (?, 'Mixed Refund Hospital', ?, ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                    """, organization, "ORG-" + organization, organization.toString(),
                    organization + "@example.test", now, now);
            jdbc.update("""
                    INSERT INTO branches(id, organization_id, name, code, timezone,
                        status, created_at, updated_at)
                    VALUES (?, ?, 'Mixed Refund Branch', ?, 'UTC', 'ACTIVE', ?, ?)
                    """, branch, organization, "BR-" + branch, now, now);
            jdbc.update("""
                    INSERT INTO patients(id, organization_id, uhid, first_name, last_name,
                        status, created_at, updated_at)
                    VALUES (?, ?, ?, 'Mixed', 'Patient', 'ACTIVE', ?, ?)
                    """, patient, organization, "UHID-" + patient, now, now);
            UUID firstMethod = paymentMethod(organization);
            UUID secondMethod = paymentMethod(organization);
            jdbc.update("""
                    INSERT INTO appointments(id, organization_id, branch_id, patient_id,
                        appointment_number, scheduled_start_at, consultation_fee_snapshot,
                        consultation_currency, status, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, 100, 'INR', 'BOOKED', ?, ?)
                    """, appointment, organization, branch, patient, "APT-" + appointment, now, now, now);
            jdbc.update("""
                    INSERT INTO patient_bills(id, organization_id, branch_id, patient_id, appointment_id,
                        status, grand_total, paid_amount, outstanding_amount, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, 'ISSUED', 100, 100, 0, ?, ?)
                    """, bill, organization, branch, patient, appointment, now, now);
            jdbc.update("""
                    INSERT INTO refund_methods(id, organization_id, name, code, status, created_at, updated_at)
                    VALUES (?, ?, 'Cash', 'CASH', 'ACTIVE', ?, ?)
                    """, refundMethod, organization, now, now);

            new TransactionTemplate(transactionManager).execute(status -> {
                jdbc.update("""
                        INSERT INTO patient_payment_collections(id, organization_id, branch_id, patient_bill_id,
                            patient_id, currency_code, collection_type, total_amount, collected_at, collected_by, created_at)
                        VALUES (?, ?, ?, ?, ?, 'INR', 'MIXED', 100, ?, ?, ?)
                        """, collection, organization, branch, bill, patient, now, staffId, now);
                jdbc.update("""
                        INSERT INTO patient_payments(id, patient_bill_id, patient_id, payment_method_id,
                            patient_payment_collection_id, mixed_collection_id, amount, currency_code, status,
                            paid_at, reference_number, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, 60, 'INR', 'SUCCESS', ?, 'UPI-MIX-60', ?, ?),
                               (?, ?, ?, ?, ?, ?, 40, 'INR', 'SUCCESS', ?, 'CARD-MIX-40', ?, ?)
                        """, firstPayment, bill, patient, firstMethod, collection, collection, now, now, now,
                        secondPayment, bill, patient, secondMethod, collection, collection, now, now, now);
                jdbc.update("""
                        INSERT INTO patient_receipts(id, patient_payment_id, patient_bill_id,
                            organization_id, branch_id, receipt_number, issued_at, created_at, remaining_balance_snapshot)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0), (?, ?, ?, ?, ?, ?, ?, ?, 0)
                        """, firstReceipt, firstPayment, bill, organization, branch, firstReceiptNumber, now, now,
                        secondReceipt, secondPayment, bill, organization, branch, secondReceiptNumber, now, now);
                return null;
            });
            return new MixedConsultationFixture(appointment, bill, organization, branch, collection,
                    List.of(firstPayment, secondPayment), List.of(firstReceipt, secondReceipt),
                    List.of(firstReceiptNumber, secondReceiptNumber), refundMethod);
    }

    private void assertMixedCollectionMembership(MixedConsultationFixture fixture) {
        assertThat(fixture.payments()).doesNotHaveDuplicates();
        assertThat(jdbc.queryForList("""
                SELECT id FROM patient_payments
                WHERE patient_payment_collection_id = ? AND status IN ('SUCCESS', 'COMPLETED')
                """, UUID.class, fixture.collection()))
                .containsExactlyInAnyOrderElementsOf(fixture.payments());
        assertThat(jdbc.queryForList("""
                SELECT DISTINCT patient_payment_collection_id FROM patient_payments
                WHERE id IN (?, ?)
                """, UUID.class, fixture.payments().get(0), fixture.payments().get(1)))
                .containsExactly(fixture.collection());
        assertThat(jdbc.queryForList("""
                SELECT id FROM patient_receipts WHERE id IN (?, ?)
                """, UUID.class, fixture.receipts().get(0), fixture.receipts().get(1)))
                .containsExactlyInAnyOrderElementsOf(fixture.receipts());
    }

    private Fixture fixture(BigDecimal outstanding) {
        UUID organization = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        UUID patient = UUID.randomUUID();
        UUID bill = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        String reference = UUID.randomUUID().toString();
        Timestamp now = Timestamp.from(java.time.Instant.now());
        jdbc.update("""
                INSERT INTO organizations(id, name, code, slug, email, timezone, currency_code,
                    status, created_at, updated_at)
                VALUES (?, 'Callback Test Hospital', ?, ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                """, organization, "ORG-" + organization, organization.toString(),
                organization + "@example.test", now, now);
        jdbc.update("""
                INSERT INTO branches(id, organization_id, name, code, timezone, status, created_at, updated_at)
                VALUES (?, ?, 'Callback Test Branch', ?, 'UTC', 'ACTIVE', ?, ?)
                """, branch, organization, "BR-" + branch, now, now);
        jdbc.update("""
                INSERT INTO patients(id, organization_id, uhid, first_name, last_name, status, created_at, updated_at)
                VALUES (?, ?, ?, 'Callback', 'Patient', 'ACTIVE', ?, ?)
                """, patient, organization, "UHID-" + patient, now, now);
        jdbc.update("""
                INSERT INTO patient_bills(id, organization_id, branch_id, patient_id,
                    status, grand_total, paid_amount, outstanding_amount)
                VALUES (?, ?, ?, ?, 'ISSUED', 100, 0, ?)
                """, bill, organization, branch, patient, outstanding);
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.update("""
                    INSERT INTO patient_payment_collections(id, organization_id, branch_id, patient_bill_id,
                        patient_id, currency_code, collection_type, total_amount, collected_at, created_at)
                    VALUES (?, ?, ?, ?, ?, 'INR', 'SINGLE', 0, ?, ?)
                    """, payment, organization, branch, bill, patient, now, now);
            jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id, patient_payment_collection_id,
                        amount, currency_code, status)
                    VALUES (?, ?, ?, ?, 100, 'INR', 'PENDING')
                    """, payment, bill, patient, payment);
            jdbc.update("INSERT INTO patient_payment_transactions(id, patient_payment_id, transaction_reference, amount, status) VALUES (?, ?, ?, 100, 'PENDING')", UUID.randomUUID(), payment, reference);
            return null;
        });
        return new Fixture(bill, payment, organization, branch, reference);
    }

    @Test void simultaneousCallbacksApplyBalanceReceiptAndAuditExactlyOnce() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            var futures = new ArrayList<Future<PatientPaymentResponse>>();
            for (int i = 0; i < 6; i++) futures.add(pool.submit(() -> {
                if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                return payments.completeFromGateway(f.callback("SUCCESS"));
            }));
            start.countDown();
            for (var result : futures) assertThat(result.get(30, TimeUnit.SECONDS).status()).isEqualTo("SUCCESS");
        }
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("SELECT outstanding_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM patient_receipts WHERE patient_payment_id=?", Integer.class, f.payment())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE entity_id=? AND action='PATIENT_PAYMENT_WEBHOOK'", Integer.class, f.payment())).isEqualTo(1);
    }

    @Test void rejectedOverpaymentRollsBackAttemptAndPayment() {
        Fixture f = fixture(new BigDecimal("50"));
        assertThatThrownBy(() -> payments.completeFromGateway(f.callback("SUCCESS"))).isInstanceOf(ConflictException.class);
        assertThat(jdbc.queryForObject("SELECT status FROM patient_payment_transactions WHERE transaction_reference=?", String.class, f.reference())).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT status FROM patient_payments WHERE id=?", String.class, f.payment())).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM patient_receipts WHERE patient_payment_id=?", Integer.class, f.payment())).isZero();
    }

    @Test void mismatchedReferenceCannotCompleteAnotherPayment() {
        Fixture first = fixture(new BigDecimal("100")), second = fixture(new BigDecimal("100"));
        assertThatThrownBy(() -> payments.completeFromGateway(new PatientPaymentWebhookRequest(second.payment(), first.reference(), "SUCCESS", null, null)))
                .isInstanceOf(ConflictException.class);
        assertThat(jdbc.queryForObject("SELECT status FROM patient_payments WHERE id=?", String.class, second.payment())).isEqualTo("PENDING");
    }

    @Test void failedAttemptCannotBeReusedForSuccess() {
        Fixture f = fixture(new BigDecimal("100"));
        payments.completeFromGateway(f.callback("FAILED"));
        assertThatThrownBy(() -> payments.completeFromGateway(f.callback("SUCCESS"))).isInstanceOf(ConflictException.class);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("0");
    }

    @Test void concurrentRefundApprovalsCannotExceedSuccessfulPayment() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        payments.completeFromGateway(f.callback("SUCCESS"));
        UUID organization = f.organization(), branch = f.branch();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        for (UUID id : new UUID[]{first, second}) {
            jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount, status)
                    VALUES (?, ?, ?, 80, 'REQUESTED')
                    """, id, f.payment(), f.bill());
        }
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            var futures = new ArrayList<Future<Boolean>>();
            for (UUID id : new UUID[]{first, second}) futures.add(pool.submit(() -> {
                authenticate(organization, branch);
                try {
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                    refunds.approve(id);
                    return true;
                } catch (ConflictException expected) {
                    return false;
                } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
            }));
            start.countDown();
            int successful = 0;
            for (var result : futures) if (result.get(30, TimeUnit.SECONDS)) successful++;
            assertThat(successful).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject("SELECT sum(amount) FROM patient_refunds WHERE patient_payment_id=? AND status='APPROVED'", BigDecimal.class, f.payment()))
                .isEqualByComparingTo("80");
    }

    @Test void concurrentDistinctProcessingKeepsPaymentRefundBalanceConsistent() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        payments.completeFromGateway(f.callback("SUCCESS"));
        UUID organization = f.organization(), branch = f.branch();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        Timestamp approvedAt = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount, status,
                    approved_by, approved_at)
                VALUES (?, ?, ?, 40, 'APPROVED', ?, ?), (?, ?, ?, 40, 'APPROVED', ?, ?)
                """, first, f.payment(), f.bill(), staffId, approvedAt,
                second, f.payment(), f.bill(), staffId, approvedAt);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            java.util.List<java.util.concurrent.Future<Boolean>> futures = new java.util.ArrayList<>();
            for (UUID id : new UUID[]{first, second}) {
                futures.add(pool.submit(() -> {
                    authenticate(organization, branch);
                    try {
                        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                        refunds.process(id, new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                                "CASH", new BigDecimal("40"), Instant.now(), null, "Concurrent offline refund"));
                        return true;
                    } catch (ConflictException | com.hms.common.exception.InvalidStateTransitionException expected) {
                        return false;
                    } finally {
                        org.springframework.security.core.context.SecurityContextHolder.clearContext();
                    }
                }));
            }
            start.countDown();
            int successful = 0;
            for (var result : futures) if (result.get(30, TimeUnit.SECONDS)) successful++;
            assertThat(successful).isEqualTo(2);
        }
        assertThat(jdbc.queryForObject("""
                SELECT committed_amount
                FROM patient_payment_refund_balances
                WHERE patient_payment_id = ?
                """, BigDecimal.class, f.payment())).isEqualByComparingTo("80");
    }

    @Test void multiplePartialRefundsCanReachFullPaymentAmount() {
        Fixture f = fixture(new BigDecimal("100"));
        payments.completeFromGateway(f.callback("SUCCESS"));
        UUID organization = f.organization(), branch = f.branch();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        Timestamp approvedAt = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount, status,
                    approved_by, approved_at)
                VALUES (?, ?, ?, 60, 'APPROVED', ?, ?), (?, ?, ?, 40, 'APPROVED', ?, ?)
                """, first, f.payment(), f.bill(), staffId, approvedAt,
                second, f.payment(), f.bill(), staffId, approvedAt);
        authenticate(organization, branch);
        try {
            refunds.process(first, new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                    "CASH", new BigDecimal("60"), Instant.now(), null, "First partial"));
            refunds.process(second, new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                    "UPI", new BigDecimal("40"), Instant.now(), "UPI-FULL", "Second partial"));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertThat(jdbc.queryForObject("""
                SELECT committed_amount
                FROM patient_payment_refund_balances
                WHERE patient_payment_id = ?
                """, BigDecimal.class, f.payment())).isEqualByComparingTo("100");
    }

    @Test void mixedTenderRefundsAreIndependentAndPreserveCollectionTotals() {
        MixedConsultationFixture f = mixedConsultationFixture();
        assertMixedCollectionMembership(f);
        authenticate(f.organization(), f.branch());
        PatientRefundResponse first = refunds.request(new PatientRefundRequest(
                f.payments().get(0), f.refundMethod(), new BigDecimal("20"), "Partial tender refund"));
        PatientRefundResponse second = refunds.request(new PatientRefundRequest(
                f.payments().get(1), f.refundMethod(), new BigDecimal("40"), "Independent tender refund"));
        refunds.approve(first.id());
        refunds.approve(second.id());
        refunds.process(first.id(), new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                "CASH", new BigDecimal("20"), Instant.now(), null, "Offline cash refund"));
        refunds.process(second.id(), new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                "UPI", new BigDecimal("40"), Instant.now(), "UPI-REFUND-40", "Offline UPI refund"));

        assertThatThrownBy(() -> refunds.request(new PatientRefundRequest(
                f.payments().get(0), f.refundMethod(), new BigDecimal("41"), "Over tender limit")))
                .isInstanceOf(ConflictException.class);
        assertThat(jdbc.queryForObject("""
                SELECT committed_amount FROM patient_payment_refund_balances WHERE patient_payment_id = ?
                """, BigDecimal.class, f.payments().get(0))).isEqualByComparingTo("20");
        assertThat(jdbc.queryForObject("""
                SELECT committed_amount FROM patient_payment_refund_balances WHERE patient_payment_id = ?
                """, BigDecimal.class, f.payments().get(1))).isEqualByComparingTo("40");

        var firstReceipt = refunds.receipt(first.id());
        var secondReceipt = refunds.receipt(second.id());
        assertThat(firstReceipt.originalReceiptNumber()).isEqualTo(f.receiptNumbers().get(0));
        assertThat(secondReceipt.originalReceiptNumber()).isEqualTo(f.receiptNumbers().get(1));
        assertThat(firstReceipt.refundId()).isEqualTo(first.id());
        assertThat(secondReceipt.refundId()).isEqualTo(second.id());

        var history = appointmentBilling.paymentHistory(f.appointment());
        assertThat(history).hasSize(2);
        assertThat(history).anySatisfy(payment -> {
            assertThat(payment.paymentId()).isEqualTo(f.payments().get(0));
            assertThat(payment.remainingRefundableAmount()).isEqualByComparingTo("40");
        });
        assertThat(history).anySatisfy(payment -> {
            assertThat(payment.paymentId()).isEqualTo(f.payments().get(1));
            assertThat(payment.remainingRefundableAmount()).isEqualByComparingTo("0");
        });
        assertThat(jdbc.queryForObject("""
                SELECT total_amount FROM patient_payment_collections WHERE id = ?
                """, BigDecimal.class, f.collection())).isEqualByComparingTo("100");
        assertThat(jdbc.queryForList("""
                SELECT amount FROM patient_payments WHERE patient_payment_collection_id = ?
                ORDER BY amount DESC
                """, BigDecimal.class, f.collection())).containsExactly(
                new BigDecimal("60.0000"), new BigDecimal("40.0000"));
        assertThat(jdbc.queryForList("""
                SELECT receipt_number FROM patient_receipts
                WHERE patient_payment_id IN (?, ?)
                """, String.class, f.payments().get(0), f.payments().get(1)))
                .containsExactlyInAnyOrderElementsOf(f.receiptNumbers());
        assertThat(jdbc.queryForObject("""
                SELECT paid_amount FROM patient_bills WHERE id = ?
                """, BigDecimal.class, f.bill())).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("""
                SELECT outstanding_amount FROM patient_bills WHERE id = ?
                """, BigDecimal.class, f.bill())).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("""
                SELECT sum(r.amount) FROM patient_refunds r
                JOIN patient_payments p ON p.id = r.patient_payment_id
                WHERE p.patient_bill_id = ? AND r.status = 'PROCESSED'
                """, BigDecimal.class, f.bill())).isEqualByComparingTo("60");
        assertThat(jdbc.queryForObject("""
                SELECT
                    (SELECT sum(amount) FROM patient_payments
                     WHERE patient_payment_collection_id = ? AND status IN ('SUCCESS', 'COMPLETED'))
                    -
                    (SELECT sum(r.amount) FROM patient_refunds r
                     JOIN patient_payments p ON p.id = r.patient_payment_id
                     WHERE p.patient_bill_id = ? AND r.status = 'PROCESSED')
                """, BigDecimal.class, f.collection(), f.bill())).isEqualByComparingTo("40");
    }

    @Test void fullMixedCollectionRefundIssuesOneReceiptPerTenderAndReconcilesToZero() {
        MixedConsultationFixture f = mixedConsultationFixture();
        assertMixedCollectionMembership(f);
        authenticate(f.organization(), f.branch());
        List<PatientRefundResponse> requests = List.of(
                refunds.request(new PatientRefundRequest(
                        f.payments().get(0), f.refundMethod(), new BigDecimal("60"), "Full tender refund")),
                refunds.request(new PatientRefundRequest(
                        f.payments().get(1), f.refundMethod(), new BigDecimal("40"), "Full tender refund")));
        requests.forEach(refund -> refunds.approve(refund.id()));
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM patient_refund_receipts
                WHERE patient_refund_id IN (?, ?)
                """, Integer.class, requests.get(0).id(), requests.get(1).id())).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT
                    (SELECT sum(amount) FROM patient_payments
                     WHERE patient_payment_collection_id = ? AND status IN ('SUCCESS', 'COMPLETED'))
                    -
                    coalesce((SELECT sum(amount) FROM patient_refunds
                              WHERE patient_payment_id IN (?, ?) AND status = 'PROCESSED'), 0)
                """, BigDecimal.class, f.collection(), f.payments().get(0), f.payments().get(1)))
                .isEqualByComparingTo("100");

        refunds.process(requests.get(0).id(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("60"), Instant.now(), null, "Offline cash refund"));
        refunds.process(requests.get(1).id(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CARD", new BigDecimal("40"), Instant.now(), "CARD-REFUND-40", "Offline card refund"));

        int auditEventsBeforeRetry = jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE entity_id IN (?, ?) AND action = 'PATIENT_REFUND_PROCESS'
                """, Integer.class, requests.get(0).id(), requests.get(1).id());
        assertThatThrownBy(() -> refunds.process(requests.get(0).id(),
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("60"), Instant.now(), null, "Duplicate execution")))
                .isInstanceOf(com.hms.common.exception.InvalidStateTransitionException.class);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM patient_refund_receipts
                WHERE patient_refund_id IN (?, ?)
                """, Integer.class, requests.get(0).id(), requests.get(1).id())).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE entity_id IN (?, ?) AND action = 'PATIENT_REFUND_PROCESS'
                """, Integer.class, requests.get(0).id(), requests.get(1).id()))
                .isEqualTo(auditEventsBeforeRetry);

        var firstReceipt = refunds.receipt(requests.get(0).id());
        var secondReceipt = refunds.receipt(requests.get(1).id());
        assertThat(firstReceipt.originalReceiptNumber()).isEqualTo(f.receiptNumbers().get(0));
        assertThat(secondReceipt.originalReceiptNumber()).isEqualTo(f.receiptNumbers().get(1));
        assertThat(jdbc.queryForObject("""
                SELECT sum(amount) FROM patient_payments
                WHERE patient_payment_collection_id = ? AND status IN ('SUCCESS', 'COMPLETED')
                """, BigDecimal.class, f.collection())).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("""
                SELECT total_amount FROM patient_payment_collections WHERE id = ?
                """, BigDecimal.class, f.collection())).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("""
                SELECT sum(amount) FROM patient_refunds
                WHERE patient_payment_id IN (?, ?) AND status = 'PROCESSED'
                """, BigDecimal.class, f.payments().get(0), f.payments().get(1)))
                .isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("""
                SELECT sum(p.amount) - sum(r.amount)
                FROM patient_payments p
                JOIN patient_refunds r ON r.patient_payment_id = p.id AND r.status = 'PROCESSED'
                WHERE p.patient_payment_collection_id = ?
                """, BigDecimal.class, f.collection())).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("""
                SELECT paid_amount FROM patient_bills WHERE id = ?
                """, BigDecimal.class, f.bill())).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("""
                SELECT outstanding_amount FROM patient_bills WHERE id = ?
                """, BigDecimal.class, f.bill())).isEqualByComparingTo("0");
        assertThat(jdbc.queryForList("""
                SELECT receipt_number FROM patient_receipts
                WHERE patient_payment_id IN (?, ?)
                """, String.class, f.payments().get(0), f.payments().get(1)))
                .containsExactlyInAnyOrderElementsOf(f.receiptNumbers());
        assertThat(appointmentBilling.paymentHistory(f.appointment()))
                .allSatisfy(payment -> assertThat(payment.remainingRefundableAmount())
                        .isEqualByComparingTo("0"));
    }

    @Test void unpaidPaymentCannotBeApprovedForRefund() {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = f.organization(), branch = f.branch(), refund = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount, status)
                VALUES (?, ?, ?, 10, 'REQUESTED')
                """, refund, f.payment(), f.bill());
        authenticate(organization, branch);
        try {
            assertThatThrownBy(() -> refunds.approve(refund)).isInstanceOf(ConflictException.class);
        } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
        assertThat(jdbc.queryForObject("SELECT status FROM patient_refunds WHERE id=?", String.class, refund)).isEqualTo("REQUESTED");
    }

    private void authenticate(UUID organization, UUID branch) {
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new com.hms.security.HmsAuthenticationToken(new com.hms.security.AuthenticatedUser(
                        staffId, organization, branch, java.util.Set.of("BILLING_STAFF"),
                        java.util.Set.of("PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS",
                                "PATIENT_REFUND_REQUEST", "PATIENT_REFUND_VIEW",
                                "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                                "PATIENT_REFUND_NON_CONSULTATION_PROCESS",
                                "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                                "PATIENT_REFUND_NON_CONSULTATION_VIEW",
                                "PATIENT_PAYMENT_CREATE", "PATIENT_PAYMENT_VIEW"),
                        0), java.util.List.of(), null));
    }

    private UUID paymentMethod(UUID organization) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO payment_methods(id, organization_id, status) VALUES (?, ?, 'ACTIVE')", id, organization);
        return id;
    }

    private int race(UUID organization, UUID branch, java.util.concurrent.Callable<?> action) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            var results = new ArrayList<Future<Boolean>>();
            for (int i = 0; i < 2; i++) results.add(pool.submit(() -> {
                authenticate(organization, branch);
                try {
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                    action.call();
                    return true;
                } catch (ConflictException | com.hms.common.exception.InvalidStateTransitionException expected) {
                    return false;
                } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
            }));
            start.countDown();
            int count = 0;
            for (var result : results) if (result.get(30, TimeUnit.SECONDS)) count++;
            return count;
        }
    }

    @Test void manualPaymentsCannotOverpayUnderConcurrency() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = f.organization(), branch = f.branch();
        PatientPaymentRequest request = new PatientPaymentRequest(paymentMethod(organization), new BigDecimal("80"), "INR", null);
        assertThat(race(organization, branch, () -> payments.create(f.bill(), request))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("80");
    }

    @Test void simultaneousProcessingProducesOneTransitionAndOneAudit() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        payments.completeFromGateway(f.callback("SUCCESS"));
        UUID organization = f.organization(), branch = f.branch(), refund = UUID.randomUUID();
        Timestamp approvedAt = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount, status,
                    approved_by, approved_at)
                VALUES (?, ?, ?, 80, 'APPROVED', ?, ?)
                """, refund, f.payment(), f.bill(), staffId, approvedAt);
        assertThat(race(organization, branch, () -> refunds.process(refund,
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", new BigDecimal("80"), Instant.now(), null, "Offline cash refund")))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE entity_id=? AND action='PATIENT_REFUND_PROCESS'", Integer.class, refund)).isEqualTo(1);
    }

    @Test void refundOperationsRejectForeignBranchAndMissingReadPermission() {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = f.organization(), refund = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount, status)
                VALUES (?, ?, ?, 10, 'REQUESTED')
                """, refund, f.payment(), f.bill());
        authenticate(organization, UUID.randomUUID());
        assertThatThrownBy(() -> refunds.get(refund)).isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> refunds.approve(refund)).isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> refunds.process(refund,
                new com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest(
                        "CASH", BigDecimal.TEN, Instant.now(), null, "Offline cash refund")))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> refunds.request(new PatientRefundRequest(f.payment(), UUID.randomUUID(), BigDecimal.ONE, null)))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThat(refunds.list(null, null, 0, 20).content()).isEmpty();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> refunds.get(refund)).isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
        assertThatThrownBy(() -> refunds.list(null, null, 0, 20)).isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
    }

    @Test void consultationRefundReportIsScopedToTheAuthorizedBranch() {
        MixedConsultationFixture fixture = mixedConsultationFixture();
        UUID refundId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, amount,
                    status, reason, created_at, updated_at)
                VALUES (?, ?, ?, 5, 'REQUESTED', 'Duplicate collection', ?, ?)
                """, refundId, fixture.payments().getFirst(), fixture.bill(), now, now);

        authenticate(fixture.organization(), fixture.branch());
        var report = refunds.consultationReport(0, 20);
        assertThat(report.content()).singleElement().satisfies(row -> {
            assertThat(row.refundId()).isEqualTo(refundId);
            assertThat(row.branchId()).isEqualTo(fixture.branch());
            assertThat(row.patientName()).isEqualTo("Mixed Patient");
            assertThat(row.originalReceiptNumber()).isEqualTo(fixture.receiptNumbers().getFirst());
        });

        authenticate(fixture.organization(), UUID.randomUUID());
        assertThat(refunds.consultationReport(0, 20).content()).isEmpty();
    }

    @Test void idempotentPaymentRetriesPersistOnePaymentAndRejectChangedPayload() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = f.organization(), branch = f.branch();
        PatientPaymentRequest request = new PatientPaymentRequest(paymentMethod(organization), new BigDecimal("20"), "INR", null);
        String key = UUID.randomUUID().toString(), operation = "PAYMENT:" + f.bill();
        assertThat(race(organization, branch, () -> idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request,
                PatientPaymentResponse.class, () -> payments.create(f.bill(), request)))).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("20");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM patient_payment_collections WHERE patient_bill_id = ?
                """, Integer.class, f.bill())).isEqualTo(2);
        authenticate(organization, branch);
        PatientPaymentResponse replay = idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request,
                PatientPaymentResponse.class, () -> { throw new AssertionError("Replay executed action"); });
        assertThat(replay.amount()).isEqualByComparingTo("20");
        PatientPaymentRequest changed = new PatientPaymentRequest(request.paymentMethodId(), BigDecimal.TEN, "INR", null);
        assertThatThrownBy(() -> idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", changed,
                PatientPaymentResponse.class, () -> payments.create(f.bill(), changed))).isInstanceOf(ConflictException.class);
    }

    @Test void failedIdempotentOperationRollsBackItsPaymentAndAllowsRetry() {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = f.organization(), branch = f.branch();
        authenticate(organization, branch);
        PatientPaymentRequest request = new PatientPaymentRequest(paymentMethod(organization), BigDecimal.TEN, "INR", null);
        String key = UUID.randomUUID().toString(), operation = "PAYMENT:" + f.bill();
        assertThatThrownBy(() -> idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request, PatientPaymentResponse.class, () -> {
            payments.create(f.bill(), request);
            throw new IllegalStateException("Simulated transaction failure");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM idempotency_records WHERE request_key=?", Integer.class, key)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM patient_payment_collections WHERE patient_bill_id = ?
                """, Integer.class, f.bill())).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM patient_payments WHERE patient_bill_id = ? AND status = 'SUCCESS'
                """, Integer.class, f.bill())).isZero();
        idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request, PatientPaymentResponse.class, () -> payments.create(f.bill(), request));
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("10");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM patient_payment_collections WHERE patient_bill_id = ?
                """, Integer.class, f.bill())).isEqualTo(2);
    }
}

