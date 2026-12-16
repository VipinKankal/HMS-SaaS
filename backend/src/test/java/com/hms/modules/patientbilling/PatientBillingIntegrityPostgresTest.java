package com.hms.modules.patientbilling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import com.hms.testing.PostgresTestDatabase;

@EnabledIf("databaseAvailable")
class PatientBillingIntegrityPostgresTest {

    static boolean databaseAvailable() {
        // This test manages disposable PostgreSQL itself via Testcontainers.
        return org.testcontainers.DockerClientFactory.instance().isDockerAvailable();
    }

    @Test
    void v170ScopesRefundPermissionsAndPreservesSuperAdminGrants() {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            Fixture fixture = createFixture(jdbc, "v170-permissions");
            migrateToV169(database);
            UUID receptionist = insertRole(jdbc, fixture.organizationId(), "RECEPTIONIST");
            UUID administrator = insertRole(jdbc, fixture.organizationId(), "HOSPITAL_ADMIN");
            UUID owner = insertRole(jdbc, fixture.organizationId(), "HOSPITAL_OWNER");
            UUID doctor = insertRole(jdbc, fixture.organizationId(), "DOCTOR");
            UUID superAdmin = insertRole(jdbc, null, "SUPER_ADMIN");

            linkRefundPermissions(jdbc, receptionist, "PATIENT_REFUND_VIEW",
                    "PATIENT_REFUND_REQUEST", "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS");
            linkRefundPermissions(jdbc, administrator, "PATIENT_REFUND_VIEW");
            linkRefundPermissions(jdbc, owner, "PATIENT_REFUND_VIEW",
                    "PATIENT_REFUND_REQUEST", "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS");
            linkRefundPermissions(jdbc, superAdmin, "PATIENT_REFUND_VIEW",
                    "PATIENT_REFUND_REQUEST", "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS");

            migrateLatest(database);

            assertThat(permissionCodes(jdbc, receptionist))
                    .contains("PATIENT_REFUND_VIEW", "PATIENT_REFUND_EXECUTE")
                    .doesNotContain("PATIENT_REFUND_REQUEST",
                            "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS",
                            "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                            "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                            "PATIENT_REFUND_NON_CONSULTATION_PROCESS");
            assertThat(permissionCodes(jdbc, administrator))
                    .contains("PATIENT_REFUND_VIEW")
                    .doesNotContain("PATIENT_REFUND_REQUEST",
                            "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS");
            assertThat(permissionCodes(jdbc, owner))
                    .contains("PATIENT_REFUND_VIEW", "PATIENT_REFUND_NON_CONSULTATION_VIEW")
                    .doesNotContain("PATIENT_REFUND_REQUEST",
                            "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS",
                            "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                            "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                            "PATIENT_REFUND_NON_CONSULTATION_PROCESS");
            assertThat(permissionCodes(jdbc, doctor))
                    .doesNotContain("PATIENT_REFUND_VIEW", "PATIENT_REFUND_REQUEST",
                            "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS",
                            "PATIENT_REFUND_NON_CONSULTATION_VIEW",
                            "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                            "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                            "PATIENT_REFUND_NON_CONSULTATION_PROCESS");
            assertThat(permissionCodes(jdbc, superAdmin))
                    .contains("PATIENT_REFUND_VIEW", "PATIENT_REFUND_REQUEST",
                            "PATIENT_REFUND_APPROVE", "PATIENT_REFUND_PROCESS")
                    .doesNotContain("PATIENT_REFUND_NON_CONSULTATION_VIEW",
                            "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                            "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                            "PATIENT_REFUND_NON_CONSULTATION_PROCESS");
        }
    }

    @Test
    void v168EnforcesApprovedAndProcessedLifecycleWithoutChangingHistoricalRows() {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            Fixture fixture = createFixture(jdbc, "v168");
            migrateLatest(database);

            UUID approvedId = UUID.randomUUID();
            UUID approverId = UUID.randomUUID();
            Timestamp approvedAt = Timestamp.from(Instant.now());
            jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, reason, approved_by, approved_at, created_at, updated_at)
                    VALUES (?, ?, ?, 10, 'APPROVED', 'Direct approved lifecycle',
                        ?, ?, ?, ?)
                    """, approvedId, fixture.paymentId(), fixture.billId(), approverId, approvedAt,
                    Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));

            assertThat(jdbc.queryForObject("""
                    SELECT committed_amount
                    FROM patient_payment_refund_balances
                    WHERE patient_payment_id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("10.0000");

            UUID ipdProcessedId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, reason, processed_at, processed_by, processed_by_name,
                        execution_method, executed_amount, created_at, updated_at)
                    VALUES (?, ?, ?, 5, 'PROCESSED', 'IPD legacy processed',
                        ?, ?, 'Legacy Processor', 'CASH', 5, ?, ?)
                    """, ipdProcessedId, fixture.paymentId(), fixture.billId(),
                    Timestamp.from(Instant.now()), UUID.randomUUID(),
                    Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));

            assertThat(jdbc.queryForObject("""
                    SELECT committed_amount
                    FROM patient_payment_refund_balances
                    WHERE patient_payment_id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("15.0000");

            UUID rejectedId = UUID.randomUUID();
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, reason, execution_method, executed_amount,
                        processed_at, processed_by, processed_by_name, created_at, updated_at)
                    VALUES (?, ?, ?, 1000, 'PROCESSED', 'Excess processed refund',
                        'CASH', 1000, ?, ?, 'Legacy Processor', ?, ?)
                    """, rejectedId, fixture.paymentId(), fixture.billId(),
                    Timestamp.from(Instant.now()), UUID.randomUUID(),
                    Timestamp.from(Instant.now()), Timestamp.from(Instant.now())))
                    .hasMessageContaining("Cumulative approved and processed refunds");

            assertThat(jdbc.queryForObject("""
                    SELECT committed_amount
                    FROM patient_payment_refund_balances
                    WHERE patient_payment_id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("15.0000");
        }
    }

    @Test
    void v169RequiresApprovalIdentityAndManualExecutionForConsultationRefunds() {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            Fixture fixture = createFixture(jdbc, "v169-lifecycle");
            UUID appointmentId = UUID.randomUUID();
            Timestamp now = Timestamp.from(Instant.now());
            jdbc.update("""
                    INSERT INTO appointments(id, organization_id, branch_id, patient_id,
                        status, created_at, updated_at)
                    VALUES (?, ?, ?, ?, 'BOOKED', ?, ?)
                    """, appointmentId, fixture.organizationId(), fixture.branchId(),
                    fixture.patientId(), now, now);
            jdbc.update("UPDATE patient_bills SET appointment_id = ? WHERE id = ?",
                    appointmentId, fixture.billId());
            migrateLatest(database);

            UUID refundId = UUID.randomUUID();
            UUID approverId = UUID.randomUUID();
            UUID processorId = UUID.randomUUID();
            Timestamp approvedAt = Timestamp.from(Instant.now());
            Timestamp processedAt = Timestamp.from(Instant.now());

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, created_at, updated_at)
                    VALUES (?, ?, ?, 10, 'APPROVED', ?, ?)
                    """, UUID.randomUUID(), fixture.paymentId(), fixture.billId(), now, now))
                    .hasMessageContaining("approver identity and timestamp");
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, approved_by, created_at, updated_at)
                    VALUES (?, ?, ?, 10, 'APPROVED', ?, ?, ?)
                    """, UUID.randomUUID(), fixture.paymentId(), fixture.billId(),
                    approverId, now, now))
                    .hasMessageContaining("approver identity and timestamp");
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, approved_by, approved_at, created_at, updated_at)
                    VALUES (?, ?, ?, 10, 'REQUESTED', ?, ?, ?, ?)
                    """, UUID.randomUUID(), fixture.paymentId(), fixture.billId(),
                    approverId, approvedAt, now, now))
                    .hasMessageContaining("REQUESTED refund cannot contain");
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, created_at, updated_at)
                    VALUES (?, ?, ?, 10, 'PROCESSED', ?, ?)
                    """, UUID.randomUUID(), fixture.paymentId(), fixture.billId(), now, now))
                    .hasMessageContaining("manual execution identity");
            assertThat(jdbc.queryForObject("""
                    SELECT committed_amount FROM patient_payment_refund_balances
                    WHERE patient_payment_id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("0");
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM patient_refund_receipts
                    """, Integer.class)).isZero();
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM audit_logs WHERE entity_type = 'PatientRefund'
                    """, Integer.class)).isZero();

            jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, created_at, updated_at)
                    VALUES (?, ?, ?, 10, 'REQUESTED', ?, ?)
                    """, refundId, fixture.paymentId(), fixture.billId(), now, now);
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_refunds
                    SET status = 'APPROVED', approved_by = ?, approved_at = NULL
                    WHERE id = ?
                    """, approverId, refundId))
                    .hasMessageContaining("approver identity and timestamp");

            jdbc.update("""
                    UPDATE patient_refunds
                    SET status = 'APPROVED', approved_by = ?, approved_at = ?
                    WHERE id = ?
                    """, approverId, approvedAt, refundId);
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_refunds SET approved_at = NULL WHERE id = ?
                    """, refundId))
                    .hasMessageContaining("approver identity and timestamp");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_refunds SET approved_by = NULL WHERE id = ?
                    """, refundId))
                    .hasMessageContaining("approver identity and timestamp");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_refunds
                    SET status = 'PROCESSED', execution_method = 'CASH',
                        executed_amount = 9, processed_at = ?, processed_by = ?
                    WHERE id = ?
                    """, processedAt, processorId, refundId))
                    .hasMessageContaining("manual execution identity");
            assertThat(jdbc.queryForObject("""
                    SELECT committed_amount FROM patient_payment_refund_balances
                    WHERE patient_payment_id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("10");
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM patient_refund_receipts WHERE patient_refund_id = ?
                    """, Integer.class, refundId)).isZero();
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM audit_logs WHERE entity_id = ?
                    """, Integer.class, refundId)).isZero();

            jdbc.update("""
                    UPDATE patient_refunds
                    SET status = 'PROCESSED', execution_method = 'CASH',
                        executed_amount = 10, processed_at = ?, processed_by = ?
                    WHERE id = ?
                    """, processedAt, processorId, refundId);
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_refunds SET amount = 9 WHERE id = ?
                    """, refundId))
                    .hasMessageContaining("financial identity fields are immutable");
            assertThat(jdbc.queryForObject("""
                    SELECT status FROM patient_refunds WHERE id = ?
                    """, String.class, refundId)).isEqualTo("PROCESSED");
        }
    }

    @Test
    void successfulPaymentReceiptAndCollectionFinancialRecordsAreImmutable() {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            Fixture fixture = createFixture(jdbc, "immutability");
            UUID appointmentId = UUID.randomUUID();
            Timestamp now = Timestamp.from(Instant.now());
            jdbc.update("""
                    INSERT INTO appointments(id, organization_id, branch_id, patient_id,
                        status, created_at, updated_at)
                    VALUES (?, ?, ?, ?, 'BOOKED', ?, ?)
                    """, appointmentId, fixture.organizationId(), fixture.branchId(),
                    fixture.patientId(), now, now);
            jdbc.update("UPDATE patient_bills SET appointment_id = ? WHERE id = ?",
                    appointmentId, fixture.billId());
            migrateLatest(database);

            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_payments SET amount = 99 WHERE id = ?
                    """, fixture.paymentId()))
                    .hasMessageContaining("financial details are immutable");
            assertThatThrownBy(() -> jdbc.update("""
                    DELETE FROM patient_payments WHERE id = ?
                    """, fixture.paymentId()))
                    .hasMessageContaining("cannot be deleted");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_receipts SET receipt_number = 'CHANGED' WHERE id = ?
                    """, fixture.receiptId()))
                    .hasMessageContaining("receipts are immutable");
            assertThatThrownBy(() -> jdbc.update("""
                    DELETE FROM patient_receipts WHERE id = ?
                    """, fixture.receiptId()))
                    .hasMessageContaining("receipts are immutable");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_payment_collections SET total_amount = 99 WHERE id = ?
                    """, fixture.paymentId()))
                    .hasMessageContaining("does not equal its successful tenders");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_payments SET patient_payment_collection_id = ?
                    WHERE id = ?
                    """, UUID.randomUUID(), fixture.paymentId()))
                    .hasMessageContaining("financial details are immutable");
            assertThat(jdbc.queryForObject("""
                    SELECT amount FROM patient_payments WHERE id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("100");
            assertThat(jdbc.queryForObject("""
                    SELECT receipt_number FROM patient_receipts WHERE id = ?
                    """, String.class, fixture.receiptId())).startsWith("RCP-LEGACY-");
        }
    }

    @Test
    void refundAnomalyReportFindsLegacyApprovalGapsWithoutChangingData() throws IOException {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            Fixture fixture = createFixture(jdbc, "anomaly-report");
            migrateToV168(database);
            UUID historicalRefundId = UUID.randomUUID();
            Timestamp now = Timestamp.from(Instant.now());
            jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id,
                        amount, status, created_at, updated_at)
                    VALUES (?, ?, ?, 5, 'APPROVED', ?, ?)
                    """, historicalRefundId, fixture.paymentId(), fixture.billId(), now, now);
            migrateLatest(database);

            String report = new ClassPathResource("db/patient_refund_anomaly_report.sql")
                    .getContentAsString(StandardCharsets.UTF_8);
            assertThat(jdbc.query(report, (resultSet, rowNumber) ->
                    resultSet.getString("anomaly")))
                    .containsExactlyInAnyOrder(
                            "APPROVED_MISSING_APPROVED_BY",
                            "APPROVED_MISSING_APPROVED_AT");
            assertThat(jdbc.queryForMap("""
                    SELECT approved_by, approved_at FROM patient_refunds WHERE id = ?
                    """, historicalRefundId))
                    .containsEntry("approved_by", null)
                    .containsEntry("approved_at", null);
            assertThat(jdbc.queryForObject("""
                    SELECT committed_amount FROM patient_payment_refund_balances
                    WHERE patient_payment_id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId()))
                    .isEqualByComparingTo("5");
        }
    }

    @Test
    void upgradesV164DataBackfillsScopeAndEnforcesIntegrity() throws IOException {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            Fixture fixture = createFixture(jdbc, "one");
            MixedFixture mixed = insertLegacyMixedGroup(jdbc, fixture, "mixed");

            String preflight = new ClassPathResource("db/patient_billing_integrity_preflight.sql")
                    .getContentAsString(StandardCharsets.UTF_8);
            assertThat(jdbc.query(preflight, (resultSet, rowNumber) ->
                    resultSet.getString("anomaly"))).isEmpty();

            migrateLatest(database);

            assertIndexExists(jdbc, "idx_patient_payments_bill");
            assertIndexExists(jdbc, "idx_patient_payment_transactions_payment");
            assertIndexExists(jdbc, "idx_patient_refunds_payment");

            assertThat(jdbc.queryForMap("""
                    SELECT patient_bill_id, organization_id, branch_id, remaining_balance_snapshot
                    FROM patient_receipts WHERE id = ?
                    """, fixture.receiptId()))
                    .containsEntry("patient_bill_id", fixture.billId())
                    .containsEntry("organization_id", fixture.organizationId())
                    .containsEntry("branch_id", fixture.branchId())
                    .containsEntry("remaining_balance_snapshot", null);

            assertThat(jdbc.queryForList("""
                    SELECT id FROM patient_payments
                    WHERE mixed_collection_id = ? ORDER BY id
                    """, UUID.class, mixed.collectionId()))
                    .containsExactlyInAnyOrderElementsOf(mixed.paymentIds());
            assertThat(jdbc.queryForObject("""
                    SELECT total_amount FROM patient_payment_collections WHERE id = ?
                    """, java.math.BigDecimal.class, mixed.collectionId()))
                    .isEqualByComparingTo("30.0000");
            assertThat(jdbc.queryForList("""
                    SELECT id FROM patient_receipts
                    WHERE patient_payment_id IN (?, ?) ORDER BY id
                    """, UUID.class, mixed.paymentIds().get(0), mixed.paymentIds().get(1)))
                    .containsExactlyInAnyOrderElementsOf(mixed.receiptIds());
            assertThat(jdbc.queryForObject("""
                    SELECT patient_payment_id FROM patient_refunds WHERE id = ?
                    """, UUID.class, mixed.refundId())).isEqualTo(mixed.paymentIds().get(0));
            assertThat(jdbc.queryForObject("""
                    SELECT outstanding_amount FROM patient_bills WHERE id = ?
                    """, java.math.BigDecimal.class, fixture.billId()))
                    .isEqualByComparingTo("0");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_payments SET patient_id = NULL WHERE id = ?
                    """, mixed.paymentIds().get(0)))
                    .hasMessageContaining("different patient");

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id)
                    VALUES (?, ?, ?)
                    """, UUID.randomUUID(), UUID.randomUUID(), fixture.patientId()))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_payment_transactions(id, patient_payment_id)
                    VALUES (?, ?)
                    """, UUID.randomUUID(), UUID.randomUUID()))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id)
                    VALUES (?, ?, ?)
                    """, UUID.randomUUID(), UUID.randomUUID(), fixture.billId()))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_receipts(id, patient_payment_id, patient_bill_id,
                                                 organization_id, branch_id, receipt_number)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), UUID.randomUUID(), fixture.billId(),
                    fixture.organizationId(), fixture.branchId(), "ORPHAN"))
                    .isInstanceOf(DataIntegrityViolationException.class);

            UUID secondPayment = insertPayment(jdbc, fixture.billId(), fixture.patientId());
            insertReceipt(jdbc, fixture, secondPayment, fixture.branchId(), "RCP-SAME");
            UUID thirdPayment = insertPayment(jdbc, fixture.billId(), fixture.patientId());
            assertThatThrownBy(() -> insertReceipt(jdbc, fixture, thirdPayment, fixture.branchId(),
                    "RCP-SAME"))
                    .isInstanceOf(DataIntegrityViolationException.class);

            Fixture otherBranch = createBranchFixture(jdbc, fixture, "two");
            insertReceipt(jdbc, otherBranch, otherBranch.paymentId(), otherBranch.branchId(), "RCP-SAME");

            UUID otherPatient = insertPatient(jdbc, fixture.organizationId(), "other");
            assertThatThrownBy(() -> insertPayment(jdbc, fixture.billId(), otherPatient))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThatThrownBy(() -> insertReceipt(jdbc, fixture, secondPayment,
                    otherBranch.branchId(), "RCP-WRONG-BRANCH"))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id,
                        amount, currency_code, status, patient_payment_collection_id)
                    VALUES (?, ?, ?, 1, 'INR', 'SUCCESS', ?)
                    """, UUID.randomUUID(), otherBranch.billId(), otherBranch.patientId(), fixture.paymentId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id,
                        amount, currency_code, status, patient_payment_collection_id)
                    VALUES (?, ?, ?, 1, 'USD', 'SUCCESS', ?)
                    """, UUID.randomUUID(), fixture.billId(), fixture.patientId(), fixture.paymentId()))
                    .isInstanceOf(DataIntegrityViolationException.class);

            Fixture otherOrganization = createOtherOrganizationFixture(jdbc, "other-org");
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id,
                        amount, currency_code, status, patient_payment_collection_id)
                    VALUES (?, ?, ?, 1, 'INR', 'SUCCESS', ?)
                    """, UUID.randomUUID(), otherOrganization.billId(), otherOrganization.patientId(),
                    fixture.paymentId()))
                    .isInstanceOf(DataIntegrityViolationException.class);

            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, status)
                    VALUES (?, ?, ?, 'REQUESTED')
                    """, UUID.randomUUID(), fixture.paymentId(), otherBranch.billId()))
                    .isInstanceOf(DataIntegrityViolationException.class);

            UUID refundId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO patient_refunds(id, patient_payment_id, patient_bill_id, status, amount,
                        execution_method, executed_amount, processed_at, processed_by, processed_by_name)
                    VALUES (?, ?, ?, 'PROCESSED', 10, 'CASH', 10, ?, ?, 'Legacy Processor')
                    """, refundId, fixture.paymentId(), fixture.billId(),
                    Timestamp.from(Instant.now()), UUID.randomUUID());
            assertThatThrownBy(() -> jdbc.update("""
                    INSERT INTO patient_refund_receipts(id, patient_refund_id, patient_bill_id,
                        organization_id, branch_id, receipt_number, issued_at, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID(), refundId, otherBranch.billId(),
                    fixture.organizationId(), otherBranch.branchId(), "RFR-WRONG-SCOPE",
                    Timestamp.from(Instant.now()), Timestamp.from(Instant.now())))
                    .isInstanceOf(DataIntegrityViolationException.class);

            jdbc.update("""
                    INSERT INTO patient_payment_transactions(id, patient_payment_id, status)
                    VALUES (?, ?, 'SUCCESS')
                    """, UUID.randomUUID(), fixture.paymentId());

            assertThatThrownBy(() -> jdbc.update("DELETE FROM patient_bills WHERE id = ?", fixture.billId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update("DELETE FROM patient_payments WHERE id = ?", fixture.paymentId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update(
                    "DELETE FROM patient_payment_collections WHERE id = ?", fixture.paymentId()))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_payment_collections SET total_amount = 999
                    WHERE id = ?
                    """, fixture.paymentId()))
                    .hasMessageContaining("does not equal its successful tenders");
            assertThatThrownBy(() -> jdbc.update("""
                    UPDATE patient_payment_collections SET currency_code = 'USD'
                    WHERE id = ?
                    """, fixture.paymentId()))
                    .hasMessageContaining("identity and scope are immutable");
        }
    }

    @Test
    void v165PreflightRejectsLegacyOrphanWithoutApplyingMigration() {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV164(database);
            UUID orphanBillId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id)
                    VALUES (?, ?)
                    """, UUID.randomUUID(), orphanBillId);

            assertThatThrownBy(() -> migrateLatest(database))
                    .hasMessageContaining("V165 preflight failed");

            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = 'patient_receipts'
                      AND column_name = 'organization_id'
                    """, Integer.class)).isZero();
        }
    }

    @Test
    void v166PreflightRejectsCrossBillMixedCollectionWithoutChangingLegacyPayments() {
        try (PostgreSQLContainer database = startDatabase()) {
            JdbcTemplate jdbc = migrateToV165(database);
            Fixture fixture = createFixture(jdbc, "cross-bill");
            UUID collectionId = UUID.randomUUID();
            jdbc.update("UPDATE patient_payments SET mixed_collection_id = ? WHERE id = ?",
                    collectionId, fixture.paymentId());

            UUID secondBillId = UUID.randomUUID();
            UUID secondPaymentId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO patient_bills(id, organization_id, branch_id, patient_id,
                        status, grand_total, paid_amount, outstanding_amount)
                    VALUES (?, ?, ?, ?, 'ISSUED', 10, 10, 0)
                    """, secondBillId, fixture.organizationId(), fixture.branchId(), fixture.patientId());
            jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id, amount,
                        currency_code, status, mixed_collection_id)
                    VALUES (?, ?, ?, 10, 'INR', 'SUCCESS', ?)
                    """, secondPaymentId, secondBillId, fixture.patientId(), collectionId);

            assertThatThrownBy(() -> migrateLatest(database))
                    .hasMessageContaining("V166 preflight failed")
                    .hasMessageContaining("legacy mixed collection");

            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM patient_payments WHERE mixed_collection_id = ?
                    """, Integer.class, collectionId)).isEqualTo(2);
            assertThat(jdbc.queryForObject("""
                    SELECT amount FROM patient_payments WHERE id = ?
                    """, java.math.BigDecimal.class, fixture.paymentId())).isEqualByComparingTo("100");
            assertThat(jdbc.queryForObject("""
                    SELECT patient_bill_id FROM patient_payments WHERE id = ?
                    """, UUID.class, secondPaymentId)).isEqualTo(secondBillId);
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM information_schema.tables
                    WHERE table_schema = current_schema()
                      AND table_name = 'patient_payment_collections'
                    """, Integer.class)).isZero();
        }
    }

    @SuppressWarnings("resource")
    private static PostgreSQLContainer startDatabase() {
        PostgreSQLContainer database = new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"))
                .withDatabaseName("hms_test")
                .withUsername("hms_test")
                .withPassword("hms_test");
        try {
            database.start();
            return database;
        } catch (RuntimeException exception) {
            database.close();
            throw exception;
        }
    }

    private static JdbcTemplate migrateToV164(PostgreSQLContainer database) {
        Flyway.configure()
                .dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("164"))
                .load()
                .migrate();
        return jdbc(database);
    }

    private static JdbcTemplate migrateToV165(PostgreSQLContainer database) {
        Flyway.configure()
                .dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("165"))
                .load()
                .migrate();
        return jdbc(database);
    }

    private static void migrateToV168(PostgreSQLContainer database) {
        Flyway.configure()
                .dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("168"))
                .load()
                .migrate();
    }

    private static JdbcTemplate migrateToV169(PostgreSQLContainer database) {
        Flyway.configure()
                .dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("169"))
                .load()
                .migrate();
        return jdbc(database);
    }

    private static void migrateLatest(PostgreSQLContainer database) {
        Flyway.configure()
                .dataSource(database.getJdbcUrl(), database.getUsername(), database.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    private static JdbcTemplate jdbc(PostgreSQLContainer database) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                database.getJdbcUrl(), database.getUsername(), database.getPassword());
        dataSource.setDriverClassName("org.postgresql.Driver");
        return new JdbcTemplate(dataSource);
    }

    private static UUID insertRole(JdbcTemplate jdbc, UUID organizationId, String code) {
        UUID roleId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO roles(id, organization_id, code, name, scope_type,
                                  system_role, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, TRUE, 'ACTIVE', ?, ?)
                """, roleId, organizationId, code, code,
                organizationId == null ? "PLATFORM" : "ORGANIZATION", now, now);
        return roleId;
    }

    private static void linkRefundPermissions(JdbcTemplate jdbc, UUID roleId, String... codes) {
        for (String code : codes) {
            jdbc.update("""
                    INSERT INTO role_permissions(id, role_id, permission_id, created_at)
                    SELECT ?, ?, id, NOW() FROM permissions WHERE code = ?
                    """, UUID.randomUUID(), roleId, code);
        }
    }

    private static List<String> permissionCodes(JdbcTemplate jdbc, UUID roleId) {
        return jdbc.queryForList("""
                SELECT p.code FROM role_permissions rp
                JOIN permissions p ON p.id = rp.permission_id
                WHERE rp.role_id = ?
                """, String.class, roleId);
    }

    private static Fixture createFixture(JdbcTemplate jdbc, String suffix) {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID receiptId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());

        jdbc.update("""
                INSERT INTO organizations(id, name, code, slug, email, timezone,
                                           currency_code, status, created_at, updated_at)
                VALUES (?, 'Test Hospital', ?, ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                """, organizationId, "ORG-" + suffix, organizationId + "-slug",
                organizationId + "@example.test", now, now);
        jdbc.update("""
                INSERT INTO branches(id, organization_id, name, code, timezone,
                                     status, created_at, updated_at)
                VALUES (?, ?, 'Test Branch', ?, 'UTC', 'ACTIVE', ?, ?)
                """, branchId, organizationId, "BR-" + suffix, now, now);
        UUID patientId = insertPatient(jdbc, organizationId, suffix);
        jdbc.update("""
                INSERT INTO patient_bills(id, organization_id, branch_id, patient_id,
                                          status, grand_total, paid_amount, outstanding_amount)
                VALUES (?, ?, ?, ?, 'ISSUED', 100, 100, 0)
                """, billId, organizationId, branchId, patientId);
        jdbc.update("""
                INSERT INTO patient_payments(id, patient_bill_id, patient_id, amount,
                                             currency_code, status)
                VALUES (?, ?, ?, 100, 'INR', 'SUCCESS')
                """, paymentId, billId, patientId);
        boolean receiptHasScope = Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = 'patient_receipts'
                      AND column_name = 'patient_bill_id'
                )
                """, Boolean.class));
        if (receiptHasScope) {
            jdbc.update("""
                    INSERT INTO patient_receipts(id, patient_payment_id, receipt_number,
                                                 patient_bill_id, organization_id, branch_id,
                                                 issued_at, created_at, remaining_balance_snapshot)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL)
                    """, receiptId, paymentId, "RCP-LEGACY-" + suffix, billId,
                    organizationId, branchId, now, now);
        } else {
            jdbc.update("""
                    INSERT INTO patient_receipts(id, patient_payment_id, receipt_number,
                                                 issued_at, created_at, remaining_balance_snapshot)
                    VALUES (?, ?, ?, ?, ?, NULL)
                    """, receiptId, paymentId, "RCP-LEGACY-" + suffix, now, now);
        }
        return new Fixture(organizationId, branchId, patientId, billId, paymentId, receiptId);
    }

    private static UUID insertPatient(JdbcTemplate jdbc, UUID organizationId, String suffix) {
        UUID patientId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO patients(id, organization_id, uhid, first_name, last_name,
                                     status, created_at, updated_at)
                VALUES (?, ?, ?, 'Test', 'Patient', 'ACTIVE', ?, ?)
                """, patientId, organizationId, "UHID-" + suffix, now, now);
        return patientId;
    }

    private static UUID insertPayment(JdbcTemplate jdbc, UUID billId, UUID patientId) {
        UUID paymentId = UUID.randomUUID();
        Map<String, Object> scope = jdbc.queryForMap("""
                SELECT organization_id, branch_id FROM patient_bills WHERE id = ?
                """, billId);
        UUID organizationId = (UUID) scope.get("organization_id");
        UUID branchId = (UUID) scope.get("branch_id");
        Timestamp now = Timestamp.from(Instant.now());
        TransactionTemplate transaction = new TransactionTemplate(
                new DataSourceTransactionManager(jdbc.getDataSource()));
        transaction.execute(status -> {
            jdbc.update("""
                    INSERT INTO patient_payment_collections(
                        id, organization_id, branch_id, patient_bill_id, patient_id, currency_code,
                        collection_type, total_amount, collected_at, created_at)
                    VALUES (?, ?, ?, ?, ?, 'INR', 'SINGLE', 10, ?, ?)
                    """, paymentId, organizationId, branchId, billId, patientId, now, now);
            jdbc.update("""
                    INSERT INTO patient_payments(id, patient_bill_id, patient_id, amount,
                        currency_code, status, paid_at, created_at, patient_payment_collection_id)
                    VALUES (?, ?, ?, 10, 'INR', 'SUCCESS', ?, ?, ?)
                    """, paymentId, billId, patientId, now, now, paymentId);
            return null;
        });
        return paymentId;
    }

    private static MixedFixture insertLegacyMixedGroup(JdbcTemplate jdbc, Fixture owner, String suffix) {
        UUID collectionId = UUID.randomUUID();
        UUID firstPaymentId = UUID.randomUUID();
        UUID secondPaymentId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        UUID firstReceiptId = UUID.randomUUID();
        UUID secondReceiptId = UUID.randomUUID();
        UUID refundId = UUID.randomUUID();
        Timestamp created = Timestamp.from(Instant.now());
        Timestamp firstPaid = Timestamp.from(Instant.now().minusSeconds(30));
        Timestamp secondPaid = Timestamp.from(Instant.now().minusSeconds(15));

        jdbc.update("""
                INSERT INTO patient_bills(id, organization_id, branch_id, patient_id,
                    status, grand_total, paid_amount, outstanding_amount)
                VALUES (?, ?, ?, ?, 'ISSUED', 30, 30, 0)
                """, billId, owner.organizationId(), owner.branchId(), owner.patientId());

        jdbc.update("""
                INSERT INTO patient_payments(id, patient_bill_id, patient_id, amount, currency_code,
                    status, paid_at, reference_number, mixed_collection_id, created_at, updated_at)
                VALUES (?, ?, ?, 20, 'INR', 'SUCCESS', ?, ?, ?, ?, ?)
                """, firstPaymentId, billId, owner.patientId(), firstPaid, suffix + "-UPI-1",
                collectionId, created, created);
        jdbc.update("""
                INSERT INTO patient_payments(id, patient_bill_id, patient_id, amount, currency_code,
                    status, paid_at, reference_number, mixed_collection_id, created_at, updated_at)
                VALUES (?, ?, ?, 10, 'INR', 'SUCCESS', ?, ?, ?, ?, ?)
                """, secondPaymentId, billId, owner.patientId(), secondPaid, suffix + "-CASH-2",
                collectionId, created, created);
        jdbc.update("""
                INSERT INTO patient_receipts(id, patient_payment_id, receipt_number, issued_at, created_at)
                VALUES (?, ?, ?, ?, ?), (?, ?, ?, ?, ?)
                """, firstReceiptId, firstPaymentId, "RCP-" + suffix + "-1", firstPaid, created,
                secondReceiptId, secondPaymentId, "RCP-" + suffix + "-2", secondPaid, created);
        jdbc.update("""
                INSERT INTO patient_refunds(id, patient_payment_id, amount, status, reason, processed_at,
                    created_at, updated_at)
                VALUES (?, ?, 5, 'PROCESSED', 'Legacy partial refund', ?, ?, ?)
                """, refundId, firstPaymentId, created, created, created);
        return new MixedFixture(collectionId, List.of(firstPaymentId, secondPaymentId),
                List.of(firstReceiptId, secondReceiptId), refundId);
    }

    private static Fixture createOtherOrganizationFixture(JdbcTemplate jdbc, String suffix) {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO organizations(id, name, code, slug, email, timezone,
                                           currency_code, status, created_at, updated_at)
                VALUES (?, 'Other Hospital', ?, ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                """, organizationId, "ORG-" + suffix, organizationId + "-slug",
                organizationId + "@example.test", now, now);
        jdbc.update("""
                INSERT INTO branches(id, organization_id, name, code, timezone,
                                     status, created_at, updated_at)
                VALUES (?, ?, 'Other Branch', ?, 'UTC', 'ACTIVE', ?, ?)
                """, branchId, organizationId, "BR-" + suffix, now, now);
        UUID patientId = insertPatient(jdbc, organizationId, suffix);
        jdbc.update("""
                INSERT INTO patient_bills(id, organization_id, branch_id, patient_id,
                                          status, grand_total, paid_amount, outstanding_amount)
                VALUES (?, ?, ?, ?, 'ISSUED', 10, 0, 10)
                """, billId, organizationId, branchId, patientId);
        return new Fixture(organizationId, branchId, patientId, billId, UUID.randomUUID(), UUID.randomUUID());
    }

    private static Fixture createBranchFixture(JdbcTemplate jdbc, Fixture owner, String suffix) {
        UUID branchId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO branches(id, organization_id, name, code, timezone,
                                     status, created_at, updated_at)
                VALUES (?, ?, 'Other Branch', ?, 'UTC', 'ACTIVE', ?, ?)
                """, branchId, owner.organizationId(), "BR-" + suffix, now, now);
        UUID billId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO patient_bills(id, organization_id, branch_id, patient_id,
                                          status, grand_total, paid_amount, outstanding_amount)
                VALUES (?, ?, ?, ?, 'ISSUED', 10, 10, 0)
                """, billId, owner.organizationId(), branchId, owner.patientId());
        UUID paymentId = insertPayment(jdbc, billId, owner.patientId());
        return new Fixture(owner.organizationId(), branchId, owner.patientId(), billId,
                paymentId, UUID.randomUUID());
    }

    private static void insertReceipt(
            JdbcTemplate jdbc, Fixture fixture, UUID paymentId, UUID branchId, String receiptNumber) {
        jdbc.update("""
                INSERT INTO patient_receipts(id, patient_payment_id, patient_bill_id,
                                             organization_id, branch_id, receipt_number)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), paymentId, fixture.billId(), fixture.organizationId(),
                branchId, receiptNumber);
    }

    private static void assertIndexExists(JdbcTemplate jdbc, String indexName) {
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM pg_indexes
                WHERE schemaname = current_schema() AND indexname = ?
                """, Integer.class, indexName)).isEqualTo(1);
    }

    private record Fixture(
            UUID organizationId,
            UUID branchId,
            UUID patientId,
            UUID billId,
            UUID paymentId,
            UUID receiptId) {
    }

    private record MixedFixture(
            UUID collectionId,
            List<UUID> paymentIds,
            List<UUID> receiptIds,
            UUID refundId) {
    }
}
