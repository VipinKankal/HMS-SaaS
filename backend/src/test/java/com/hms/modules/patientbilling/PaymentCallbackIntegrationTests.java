package com.hms.modules.patientbilling;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.ArrayList;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

import com.hms.common.exception.ConflictException;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentWebhookRequest;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.modules.patientbilling.service.PatientRefundService;
import com.hms.testing.PostgresTestDatabase;
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class PaymentCallbackIntegrationTests {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) { PostgresTestDatabase.configure(properties); }
    @Autowired JdbcTemplate jdbc;
    @Autowired PatientPaymentService payments;
    @Autowired PatientRefundService refunds;
    @Autowired com.hms.common.idempotency.IdempotencyService idempotency;
    private final UUID staffId = UUID.randomUUID();

    @org.junit.jupiter.api.AfterEach void clearIdentity() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    private record Fixture(UUID bill, UUID payment, String reference) {
        PatientPaymentWebhookRequest callback(String status) {
            return new PatientPaymentWebhookRequest(payment, reference, status, "00", "request");
        }
    }

    private Fixture fixture(BigDecimal outstanding) {
        UUID bill = UUID.randomUUID(), payment = UUID.randomUUID();
        String reference = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO patient_bills(id, status, grand_total, paid_amount, outstanding_amount) VALUES (?, 'ISSUED', 100, 0, ?)", bill, outstanding);
        jdbc.update("INSERT INTO patient_payments(id, patient_bill_id, amount, status) VALUES (?, ?, 100, 'PENDING')", payment, bill);
        jdbc.update("INSERT INTO patient_payment_transactions(id, patient_payment_id, transaction_reference, amount, status) VALUES (?, ?, ?, 100, 'PENDING')", UUID.randomUUID(), payment, reference);
        return new Fixture(bill, payment, reference);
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
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
        jdbc.update("UPDATE patient_bills SET organization_id=?, branch_id=? WHERE id=?", organization, branch, f.bill());
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        for (UUID id : new UUID[]{first, second}) {
            jdbc.update("INSERT INTO patient_refunds(id, patient_payment_id, amount, status) VALUES (?, ?, 80, 'REQUESTED')", id, f.payment());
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

    @Test void unpaidPaymentCannotBeApprovedForRefund() {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID(), refund = UUID.randomUUID();
        jdbc.update("UPDATE patient_bills SET organization_id=?, branch_id=? WHERE id=?", organization, branch, f.bill());
        jdbc.update("INSERT INTO patient_refunds(id, patient_payment_id, amount, status) VALUES (?, ?, 10, 'REQUESTED')", refund, f.payment());
        authenticate(organization, branch);
        try {
            assertThatThrownBy(() -> refunds.approve(refund)).isInstanceOf(ConflictException.class);
        } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
        assertThat(jdbc.queryForObject("SELECT status FROM patient_refunds WHERE id=?", String.class, refund)).isEqualTo("REQUESTED");
    }

    private void authenticate(UUID organization, UUID branch) {
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new com.hms.security.HmsAuthenticationToken(new com.hms.security.AuthenticatedUser(
                        staffId, UUID.randomUUID(), organization, branch, java.util.Set.of("BILLING_STAFF"),
                        java.util.Set.of("PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS", "PATIENT_REFUND_REQUEST", "PATIENT_REFUND_VIEW", "PATIENT_PAYMENT_CREATE"), 0), java.util.List.of(), null));
    }

    private void scope(Fixture f, UUID organization, UUID branch) {
        jdbc.update("UPDATE patient_bills SET organization_id=?, branch_id=? WHERE id=?", organization, branch, f.bill());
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
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
        scope(f, organization, branch);
        PatientPaymentRequest request = new PatientPaymentRequest(paymentMethod(organization), new BigDecimal("80"), "INR", null);
        assertThat(race(organization, branch, () -> payments.create(f.bill(), request))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("80");
    }

    @Test void simultaneousProcessingProducesOneTransitionAndOneAudit() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        payments.completeFromGateway(f.callback("SUCCESS"));
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID(), refund = UUID.randomUUID();
        scope(f, organization, branch);
        jdbc.update("INSERT INTO patient_refunds(id, patient_payment_id, amount, status) VALUES (?, ?, 80, 'APPROVED')", refund, f.payment());
        assertThat(race(organization, branch, () -> refunds.process(refund))).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE entity_id=? AND action='PATIENT_REFUND_PROCESS'", Integer.class, refund)).isEqualTo(1);
    }

    @Test void refundOperationsRejectForeignBranchAndMissingReadPermission() {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID(), refund = UUID.randomUUID();
        scope(f, organization, branch);
        jdbc.update("INSERT INTO patient_refunds(id, patient_payment_id, amount, status) VALUES (?, ?, 10, 'REQUESTED')", refund, f.payment());
        authenticate(organization, UUID.randomUUID());
        assertThatThrownBy(() -> refunds.get(refund)).isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> refunds.approve(refund)).isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> refunds.process(refund)).isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> refunds.request(new PatientRefundRequest(f.payment(), UUID.randomUUID(), BigDecimal.ONE, null)))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
        assertThat(refunds.list(null, null, 0, 20).content()).isEmpty();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> refunds.get(refund)).isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
        assertThatThrownBy(() -> refunds.list(null, null, 0, 20)).isInstanceOf(com.hms.common.exception.UnauthorizedException.class);
    }

    @Test void idempotentPaymentRetriesPersistOnePaymentAndRejectChangedPayload() throws Exception {
        Fixture f = fixture(new BigDecimal("100"));
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
        scope(f, organization, branch);
        PatientPaymentRequest request = new PatientPaymentRequest(paymentMethod(organization), new BigDecimal("20"), "INR", null);
        String key = UUID.randomUUID().toString(), operation = "PAYMENT:" + f.bill();
        assertThat(race(organization, branch, () -> idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request,
                PatientPaymentResponse.class, () -> payments.create(f.bill(), request)))).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("20");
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
        UUID organization = UUID.randomUUID(), branch = UUID.randomUUID();
        scope(f, organization, branch);
        authenticate(organization, branch);
        PatientPaymentRequest request = new PatientPaymentRequest(paymentMethod(organization), BigDecimal.TEN, "INR", null);
        String key = UUID.randomUUID().toString(), operation = "PAYMENT:" + f.bill();
        assertThatThrownBy(() -> idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request, PatientPaymentResponse.class, () -> {
            payments.create(f.bill(), request);
            throw new IllegalStateException("Simulated transaction failure");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM idempotency_records WHERE request_key=?", Integer.class, key)).isZero();
        idempotency.execute(key, operation, "PATIENT_PAYMENT_CREATE", request, PatientPaymentResponse.class, () -> payments.create(f.bill(), request));
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM patient_bills WHERE id=?", BigDecimal.class, f.bill())).isEqualByComparingTo("10");
    }
}
