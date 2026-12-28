package com.hms;


import com.hms.testing.PostgresTestDatabase;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.condition.EnabledIf;

import java.lang.reflect.Field;
import java.time.Instant;
import java.sql.Timestamp;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
@SpringBootTest(properties = {
        "logging.level.com.hms=INFO",
        "management.endpoint.health.show-details=always",
        "spring.jpa.hibernate.ddl-auto=none"
})
@AutoConfigureMockMvc
@EnabledIf("databaseAvailable")
class DatabaseFoundationIntegrationTests {

    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }

    private static final Logger log = LoggerFactory.getLogger(DatabaseFoundationIntegrationTests.class);

    @Test
    void clinicalNoteCorrectionsRetainHistoryAndPreventDuplicateSuccessors() {
        UUID original = UUID.randomUUID();
        UUID correction = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO clinical_notes (id, content, status, version_number) VALUES (?, ?, ?, ?)",
                original, "Original signed text", "AMENDED", 1);
        jdbcTemplate.update("INSERT INTO clinical_notes (id, previous_note_id, content, status, version_number) VALUES (?, ?, ?, ?, ?)",
                correction, original, "Corrected text", "DRAFT", 2);
        assertThat(jdbcTemplate.queryForObject("SELECT content FROM clinical_notes WHERE id = ?", String.class, original))
                .isEqualTo("Original signed text");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO clinical_notes (id, previous_note_id) VALUES (?, ?)", UUID.randomUUID(), original))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM clinical_notes WHERE id = ?", original))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        jdbcTemplate.update("DELETE FROM clinical_notes WHERE id = ?", correction);
        jdbcTemplate.update("DELETE FROM clinical_notes WHERE id = ?", original);
    }


    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private FeatureRepository featureRepository;

    @Autowired
    private PlanFeatureRepository planFeatureRepository;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    @Test
    void connectsRunsAllFlywayMigrationsAndReportsDatabaseHealth() throws Exception {
        assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);

        var appliedMigrations = flyway.info().applied();
        long declaredMigrationCount;
        try (var migrationFiles = Files.list(Path.of("src", "main", "resources", "db", "migration"))) {
            declaredMigrationCount = migrationFiles
                    .filter(path -> path.getFileName().toString().matches("V\\d+__.+\\.sql"))
                    .count();
        }
        assertThat(appliedMigrations).hasSize((int) declaredMigrationCount);
        assertThat(appliedMigrations).allSatisfy(migration ->
                assertThat(migration.getState()).isEqualTo(MigrationState.SUCCESS));

        assertCompleteCanonicalCatalog();
        assertNoColumnDefaults(batchOneAndTwoTables());

        assertExactForeignKeyInventory();
        assertExplicitForeignKeyTargets();
        assertUniqueConstraints();

        String defaultCollation = jdbcTemplate.queryForObject(
                "SELECT datcollate FROM pg_database WHERE datname = current_database()", String.class);
        Boolean caseSensitiveLiteralComparison = jdbcTemplate.queryForObject(
                "SELECT 'Batch1-Code' = 'batch1-code'", Boolean.class);
        assertThat(defaultCollation).isNotBlank();
        log.info("Disposable PostgreSQL code comparison: LC_COLLATE={}, "
                        + "'Batch1-Code' = 'batch1-code' is {}",
                defaultCollation, caseSensitiveLiteralComparison);

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"));
    }

    @Test
    void v182PreflightAbortsWhenRecoveryMetadataAlreadyExists() throws Exception {
        String migration = Files.readString(Path.of(
                "src", "main", "resources", "db", "migration", "V182__refresh_token_session_protocol.sql"));
        int ddlStart = migration.indexOf("ALTER TABLE refresh_tokens");
        assertThat(ddlStart).isPositive();
        String preflight = migration.substring(0, ddlStart).trim();

        jdbcTemplate.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (var statement = connection.createStatement()) {
                try {
                    statement.execute("""
                            CREATE TEMPORARY TABLE refresh_tokens (
                                recovery_secret_hash VARCHAR(64),
                                recovery_issued_at TIMESTAMPTZ,
                                recovery_expires_at TIMESTAMPTZ
                            )
                            """);
                    statement.execute("""
                            INSERT INTO refresh_tokens (recovery_secret_hash)
                            VALUES ('0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef')
                            """);
                    assertThatThrownBy(() -> statement.execute(preflight))
                            .isInstanceOf(java.sql.SQLException.class)
                            .hasMessageContaining("V182 preflight failed");
                } finally {
                    statement.execute("DROP TABLE IF EXISTS pg_temp.refresh_tokens");
                }
            }
            return null;
        });
    }

    private void assertCompleteCanonicalCatalog() throws Exception {
        Path specificationPath = firstExisting(
                Path.of("..", "docs", "HMS_SaaS_backend_5_Documents",
                        "02-Database-Specification-103-Tables", "Database-Specification-103-Tables.md"),
                Path.of("docs", "HMS_SaaS_backend_5_Documents",
                        "02-Database-Specification-103-Tables", "Database-Specification-103-Tables.md"),
                Path.of("..", "docs", "02-Database-Specification-103-Tables",
                        "Database-Specification-103-Tables.md"),
                Path.of("docs", "02-Database-Specification-103-Tables",
                        "Database-Specification-103-Tables.md"),
                Path.of("..", "report", "backend-ci", "candidate", "docs",
                        "HMS_SaaS_backend_5_Documents", "02-Database-Specification-103-Tables",
                        "Database-Specification-103-Tables.md"));
        Pattern tableHeading = Pattern.compile("^\\d+\\. TABLE\\s+\\d+\\s+.*?([a-z][a-z0-9_]*)\\s*$");
        Pattern columnRow = Pattern.compile("^([a-z][a-z0-9_]*)\\t([A-Z]+(?:\\([0-9,]+\\))?)(?:\\t(YES|NO))?(?:\\t.*)?$");
        Map<String, Map<String, TypeExpectation>> expected = new java.util.TreeMap<>();
        String currentTable = null;
        boolean inColumns = false;
        for (String line : Files.readAllLines(specificationPath, StandardCharsets.UTF_8)) {
            Matcher heading = tableHeading.matcher(line);
            if (heading.matches()) {
                currentTable = heading.group(1);
                inColumns = false;
                expected.computeIfAbsent(currentTable, ignored -> new java.util.TreeMap<>());
                continue;
            }
            if (currentTable == null) continue;
            if (line.strip().matches("Column\\s+Type(?:\\s+Required)?(?:\\s+Purpose)?")) {
                inColumns = true;
                continue;
            }
            if (inColumns) {
                Matcher row = columnRow.matcher(line);
                if (row.matches()) {
                    String marker = row.group(3) == null ? "UNSPECIFIED" : row.group(3);
                    expected.get(currentTable).put(row.group(1), typeExpectation(row.group(2), marker));
                } else {
                    inColumns = false;
                }
            }
        }
        assertThat(expected).hasSize(103);
        // Backend clinical-note versioning extends the original database catalog.
        expected.get("clinical_notes").put("previous_note_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("clinical_notes").put("consultation_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("user_credentials").put("token_version", typeExpectation("BIGINT", "YES"));
        expected.get("refresh_tokens").put("token_version", typeExpectation("BIGINT", "YES"));
        expected.get("refresh_tokens").put("session_protocol", typeExpectation("VARCHAR(32)", "YES"));
        expected.get("refresh_tokens").put("recovery_secret_hash", typeExpectation("VARCHAR(64)", "UNSPECIFIED"));
        expected.get("refresh_tokens").put("recovery_issued_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        expected.get("refresh_tokens").put("recovery_expires_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        // V35: login-account lifecycle state kept separate from employment status.
        expected.get("users").put("account_status", typeExpectation("VARCHAR(30)", "YES"));
        // V41: globally unique tenant-host routing identity.
        expected.get("organizations").put("slug", typeExpectation("VARCHAR(63)", "UNSPECIFIED"));
        expected.get("branches").put("is_main_branch", typeExpectation("BOOLEAN", "YES"));
        // V36: consultation amendment linkage for visit-allowance deduplication.
        expected.get("consultations").put("previous_consultation_id", typeExpectation("UUID", "UNSPECIFIED"));
        // Session security captures advisory client metadata on the refresh-token/session record.
        expected.get("refresh_tokens").put("ip_address", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("refresh_tokens").put("user_agent", typeExpectation("TEXT", "UNSPECIFIED"));
        // Backend notification delivery extends the original database catalog (durable queue).
        expected.get("notifications").put("recipient", typeExpectation("VARCHAR(255)", "UNSPECIFIED"));
        expected.get("notifications").put("attempt_count", typeExpectation("INTEGER", "YES"));
        expected.get("notifications").put("max_attempts", typeExpectation("INTEGER", "YES"));
        expected.get("notifications").put("next_attempt_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        expected.get("notifications").put("last_error", typeExpectation("TEXT", "UNSPECIFIED"));
        // NOTIF-03/04: in-app read acknowledgement state.
        expected.get("notifications").put("read_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        // Backend radiology study snapshot: procedure/accession captured from the parent order
        // and the server-side DICOM UID chain surfaced by the study API.
        expected.get("radiology_studies").put("procedure_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("radiology_studies").put("study_instance_uid", typeExpectation("VARCHAR(200)", "UNSPECIFIED"));
        expected.get("radiology_studies").put("series_instance_uid", typeExpectation("VARCHAR(200)", "UNSPECIFIED"));
        expected.get("radiology_studies").put("sop_instance_uid", typeExpectation("VARCHAR(200)", "UNSPECIFIED"));
        expected.get("radiology_studies").put("accession_number", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        // BWF-143: non-gateway reference captured on payment retry transactions.
        expected.get("patient_payment_transactions").put("reference_number", typeExpectation("VARCHAR(50)", "UNSPECIFIED"));
        // V49: receptionist patient-registration profile fields. These are nullable by design
        // except registration_path, whose migration default supplies NON_ABHA for legacy rows.
        expected.get("patients").put("branch_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patients").put("registered_by", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patients").put("estimated_age_years", typeExpectation("INTEGER", "UNSPECIFIED"));
        expected.get("patients").put("address_line", typeExpectation("VARCHAR(300)", "UNSPECIFIED"));
        expected.get("patients").put("city", typeExpectation("VARCHAR(120)", "UNSPECIFIED"));
        expected.get("patients").put("state", typeExpectation("VARCHAR(120)", "UNSPECIFIED"));
        expected.get("patients").put("pin_code", typeExpectation("VARCHAR(20)", "UNSPECIFIED"));
        expected.get("patients").put("emergency_contact_name", typeExpectation("VARCHAR(150)", "UNSPECIFIED"));
        expected.get("patients").put("emergency_contact_number", typeExpectation("VARCHAR(30)", "UNSPECIFIED"));
        expected.get("patients").put("emergency_contact_relationship", typeExpectation("VARCHAR(50)", "UNSPECIFIED"));
        expected.get("patients").put("guardian_name", typeExpectation("VARCHAR(150)", "UNSPECIFIED"));
        expected.get("patients").put("registration_path", typeExpectation("VARCHAR(30)", "YES"));
        expected.get("patients").put("registration_mode", typeExpectation("VARCHAR(30)", "YES"));
        expected.get("appointments").put("consultation_currency", typeExpectation("CHAR(3)", "UNSPECIFIED"));
        expected.get("appointments").put("consultation_fee_snapshot", typeExpectation("NUMERIC(19,4)", "UNSPECIFIED"));
        expected.get("appointments").put("consultation_fee_type", typeExpectation("VARCHAR(20)", "UNSPECIFIED"));
        expected.get("appointments").put("consultation_fee_version_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("appointments").put("follow_up_original_consultation_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("bed_assignments").put("ipd_currency_code", typeExpectation("CHAR(3)", "UNSPECIFIED"));
        expected.get("bed_assignments").put("ipd_daily_tariff", typeExpectation("NUMERIC(19,4)", "UNSPECIFIED"));
        expected.get("bed_assignments").put("ipd_scope_branch_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("bed_assignments").put("ipd_tariff_version_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("beds").put("active", typeExpectation("BOOLEAN", "UNSPECIFIED"));
        expected.get("beds").put("eligibility", typeExpectation("VARCHAR(30)", "UNSPECIFIED"));
        expected.get("beds").put("equipment", typeExpectation("VARCHAR(500)", "UNSPECIFIED"));
        expected.get("beds").put("notes", typeExpectation("VARCHAR(2000)", "UNSPECIFIED"));
        expected.get("lab_order_items").put("pricing_version_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("billing_unit_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("category_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("collection_method", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("created_by", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("critical_value_policy", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("fasting_instructions", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("internal_notes", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("measurement_units", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("methodology", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("patient_preparation", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("preparation_instructions", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("reference_range_config", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("reporting_department", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("sample_container", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("test_parameters", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("turnaround_hours", typeExpectation("NUMERIC(8,2)", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("updated_by", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("lab_test_masters").put("version", typeExpectation("INTEGER", "YES"));
        expected.get("patient_bill_items").put("laboratory_order_item_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patient_charges").put("laboratory_order_item_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patient_charges").put("laboratory_pricing_version_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patient_charges").put("radiology_currency_code", typeExpectation("VARCHAR(10)", "UNSPECIFIED"));
        expected.get("patient_charges").put("radiology_order_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patient_charges").put("radiology_pricing_version_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("patient_charges").put("radiology_procedure_name", typeExpectation("VARCHAR(200)", "UNSPECIFIED"));
        expected.get("patient_tax_records").put("ipd_tax_version_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("plans").put("branch_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("plans").put("monthly_visit_limit", typeExpectation("INTEGER", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("body_part", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("contrast_requirement", typeExpectation("VARCHAR(50)", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("description", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("eligibility_notes", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("equipment_requirements", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("imaging_protocol", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("internal_notes", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("modality_id", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("patient_preparation", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("reporting_department", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("reporting_turnaround", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("safety_flags", typeExpectation("TEXT", "UNSPECIFIED"));
        expected.get("radiology_procedures").put("version", typeExpectation("INTEGER", "YES"));
        expected.get("rooms").put("capacity", typeExpectation("INTEGER", "UNSPECIFIED"));
        expected.get("rooms").put("eligibility", typeExpectation("VARCHAR(30)", "UNSPECIFIED"));
        expected.get("rooms").put("facilities", typeExpectation("VARCHAR(250)", "UNSPECIFIED"));
        expected.get("rooms").put("location", typeExpectation("VARCHAR(150)", "UNSPECIFIED"));
        expected.get("rooms").put("notes", typeExpectation("VARCHAR(2000)", "UNSPECIFIED"));
        expected.get("rooms").put("room_name", typeExpectation("VARCHAR(150)", "UNSPECIFIED"));
        expected.get("saas_payments").put("receipt_reference", typeExpectation("VARCHAR(500)", "UNSPECIFIED"));
        expected.get("subscriptions").put("activation_requested_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        expected.get("subscriptions").put("activation_workflow", typeExpectation("VARCHAR(40)", "UNSPECIFIED"));
        expected.get("wards").put("building", typeExpectation("VARCHAR(100)", "UNSPECIFIED"));
        expected.get("plans").put("user_limit", typeExpectation("INTEGER", "UNSPECIFIED"));
        expected.get("saas_payments").put("submitted_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        expected.get("saas_payments").put("verification_notes", typeExpectation("VARCHAR(2000)", "UNSPECIFIED"));
        expected.get("saas_payments").put("verified_at", typeExpectation("TIMESTAMPTZ", "UNSPECIFIED"));
        expected.get("saas_payments").put("verified_by", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("subscriptions").put("activation_requested_by", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("wards").put("created_by", typeExpectation("UUID", "UNSPECIFIED"));
        expected.get("wards").put("description", typeExpectation("VARCHAR(500)", "UNSPECIFIED"));
        expected.get("wards").put("floor_number", typeExpectation("INTEGER", "UNSPECIFIED"));
        expected.get("wards").put("gender_policy", typeExpectation("VARCHAR(20)", "UNSPECIFIED"));
        expected.get("wards").put("internal_notes", typeExpectation("VARCHAR(1000)", "UNSPECIFIED"));
        expected.get("wards").put("version", typeExpectation("BIGINT", "YES"));
        // V110 removed companies and user_credentials from the runtime catalog. The document
        // still contains the historical definitions so they are excluded from the runtime
        // canonical comparison below.
        expected.remove("companies");
        expected.remove("user_credentials");
        expected.values().forEach(columns -> columns.remove("company_id"));

        // Backend reporting/export and later migrations add durable domain tables outside the
        // original 103-table document catalog.
        String[] canonicalTables = expected.keySet().toArray(String[]::new);

        Set<String> approvedExtensionTables = Set.of(
                "idempotency_records", "report_exports", "password_reset_tokens", "user_credentials",
                "break_glass_grants", "hospital_owner_invitations",
                "staff_invitations", "shift_definitions", "staff_shifts", "staff_onboarding_checklists",
                "staff_document_metadata", "branch_onboarding", "owner_usage_alerts", "visit_usage_records",
                "discharge_clearances", "discharge_clearance_history",
                "ipd_covering_doctor_authorizations", "ipd_covering_doctor_authorization_history",
                "ipd_medical_clearance_decisions", "service_price_versions",
                "doctor_fee_notification_events", "doctor_fee_operation_rows", "doctor_fee_operations",
                "doctor_fee_effective_periods", "doctor_follow_up_restrictions",
                "ipd_admission_deposit_requirements", "ipd_admission_pricing",
                "facility_setup_batches", "ipd_package_activations", "ipd_package_adjustment_decisions",
                "ipd_package_adjustment_requests",
                "ipd_package_clinical_confirmations", "ipd_package_consumption", "ipd_package_coverage_versions",
                "ipd_package_categories", "ipd_package_service_deliveries", "ipd_package_versions",
                "ipd_packages", "ipd_payer_versions", "ipd_price_operation_rows", "ipd_price_operations",
                "ipd_pricing_events", "ipd_tax_versions", "lab_billing_service_links", "lab_billing_units",
                "lab_discounts", "lab_package_composition_items", "lab_package_composition_versions",
                "lab_package_events", "lab_package_prices", "lab_packages", "lab_tax_rules",
                "laboratory_catalog_events", "laboratory_notification_dedup", "radiology_catalog_events",
                "radiology_price_operation_rows", "radiology_price_operations", "radiology_pricing_events",
                "staff_creation_requests", "staff_professional_details",
                "add_on_plans", "auth_mfa_challenges", "ipd_charge_sources", "ipd_financial_entries",
                "ipd_financial_review_requests", "ipd_package_version_services", "lab_test_categories",
                "laboratory_package_price_operations", "laboratory_price_operation_rows",
                "laboratory_price_operations", "laboratory_pricing_events", "notification_inbox_state",
                "notification_user_clear_state", "notification_user_read_state",
                "subscription_add_on_assignments", "user_mfa", "user_mfa_recovery_codes",
                "branch_setup_steps", "email_delivery_attempts", "email_outbox",
                "hospital_registration_steps", "hospital_url_history", "hospital_urls",
                "notification_events", "subscription_activations", "unified_audit_events",
                "patient_identity_reconciliation_audit", "patient_payment_collections",
                "patient_payment_refund_balances", "patient_refund_receipts",
                "bed_custom_option_selections", "branch_custom_options", "branch_service_assignments",
                "room_custom_option_selections", "service_audit_logs", "service_custom_option_selections",
                "service_custom_values", "ward_custom_option_selections", "clinical_equipment",
                "user_profile_settings",
                "email_change_requests",
                "care_templates", "care_template_medicines", "consultation_investigations");
        Set<String> allApplicationTables = new java.util.TreeSet<>(jdbcTemplate.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                  AND table_name <> 'flyway_schema_history'
                """, String.class));
        assertThat(allApplicationTables).containsAll(approvedExtensionTables);

        Set<String> actualTables = new java.util.TreeSet<>(allApplicationTables);
        actualTables.removeAll(approvedExtensionTables);
        assertThat(actualTables).containsExactlyInAnyOrderElementsOf(expected.keySet());

        for (var table : expected.entrySet()) {
            List<Map<String, Object>> actualColumns = jdbcTemplate.queryForList("""
                    SELECT column_name, data_type, character_maximum_length,
                           numeric_precision, numeric_scale, is_nullable, column_default
                    FROM information_schema.columns
                    WHERE table_schema = current_schema() AND table_name = ?
                    """, table.getKey());
            assertThat(actualColumns.stream().map(row -> (String) row.get("column_name")).toList())
                    .as("columns of %s", table.getKey())
                    .containsAll(table.getValue().keySet());
            for (var column : table.getValue().entrySet()) {
                Map<String, Object> actual = actualColumns.stream()
                        .filter(row -> column.getKey().equals(row.get("column_name")))
                        .findFirst().orElseThrow();
                TypeExpectation type = column.getValue();
                assertThat(actual.get("data_type")).as("type %s.%s", table.getKey(), column.getKey())
                        .isEqualTo(type.dataType());
                assertThat(number(actual.get("character_maximum_length")))
                        .as("length %s.%s", table.getKey(), column.getKey()).isEqualTo(type.length());
                if (type.precision() != null) {
                    assertThat(number(actual.get("numeric_precision")))
                            .as("precision %s.%s", table.getKey(), column.getKey()).isEqualTo(type.precision());
                    assertThat(number(actual.get("numeric_scale")))
                            .as("scale %s.%s", table.getKey(), column.getKey()).isEqualTo(type.scale());
                }
                Boolean approvedNullability = type.marker() == null ? null : type.marker().equals("NO");
                if (table.getKey().equals("hospital_settings")) {
                    approvedNullability = column.getKey().equals("logo_url");
                }
                // FLOW-01: the org-less platform operator account requires nullable tenant scope,
                // and organization-wide (single-branch) subscriptions carry a NULL branch_id.
                if (table.getKey().equals("users") && column.getKey().equals("organization_id")) {
                    approvedNullability = Boolean.TRUE;
                }
                if (table.getKey().equals("user_roles") && column.getKey().equals("organization_id")) {
                    approvedNullability = Boolean.TRUE;
                }
                if (table.getKey().equals("subscriptions") && column.getKey().equals("branch_id")) {
                    approvedNullability = Boolean.TRUE;
                }
                if (table.getKey().equals("subscriptions") && column.getKey().equals("start_at")) {
                    approvedNullability = Boolean.TRUE;
                }
                // V49 permits receptionist registration without a last name.
                if (table.getKey().equals("patients") && column.getKey().equals("last_name")) {
                    approvedNullability = Boolean.TRUE;
                }
                if (approvedNullability != null) {
                    assertThat(actual.get("is_nullable")).as("nullability %s.%s", table.getKey(), column.getKey())
                            .isEqualTo(approvedNullability ? "YES" : "NO");
                }
                if (!(table.getKey().equals("branches") && column.getKey().equals("is_main_branch"))
                        && (column.getKey().equals("id") || Set.of(
                        "companies", "organizations", "branches", "plans", "features", "plan_features")
                        .contains(table.getKey()))) {
                    assertThat(actual.get("column_default")).as("approved no-default rule %s.%s",
                            table.getKey(), column.getKey()).isNull();
                }
            }
        }

        List<String> primaryKeys = jdbcTemplate.queryForList("""
                SELECT table_relation.relname || '.' || attribute.attname
                FROM pg_constraint constraint_definition
                JOIN pg_class table_relation ON table_relation.oid = constraint_definition.conrelid
                JOIN pg_namespace table_schema ON table_schema.oid = table_relation.relnamespace
                JOIN unnest(constraint_definition.conkey) key_column(attnum) ON TRUE
                JOIN pg_attribute attribute ON attribute.attrelid = table_relation.oid
                    AND attribute.attnum = key_column.attnum
                WHERE table_schema.nspname = current_schema() AND constraint_definition.contype = 'p'
                  AND table_relation.relname <> 'flyway_schema_history'
                """, String.class);
        List<String> canonicalPrimaryKeys = primaryKeys.stream()
                .filter(key -> !approvedExtensionTables.contains(key.substring(0, key.indexOf('.'))))
                .toList();
        assertThat(canonicalPrimaryKeys).containsExactlyInAnyOrderElementsOf(
                expected.keySet().stream().map(table -> table + ".id").toList());
        assertNoCheckConstraints(canonicalTables);
        assertNoIndexesBeyondPrimaryAndUniqueConstraints(canonicalTables);
    }

    private static Integer number(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private static Path firstExisting(Path... candidates) {
        for (Path candidate : candidates) {
            if (Files.exists(candidate)) {
                return candidate;
            }
        }

        String specificationName = "Database-Specification-103-Tables.md";
        Path directory = Path.of("").toAbsolutePath().normalize();
        while (directory != null) {
            for (Path docsRoot : List.of(directory.resolve("docs"),
                    directory.resolve("report").resolve("backend-ci").resolve("candidate").resolve("docs"))) {
                if (Files.isDirectory(docsRoot)) {
                    try (var paths = Files.walk(docsRoot, 8)) {
                        Path match = paths
                                .filter(Files::isRegularFile)
                                .filter(path -> path.getFileName().toString().equals(specificationName))
                                .findFirst()
                                .orElse(null);
                        if (match != null) {
                            return match;
                        }
                    } catch (java.io.IOException exception) {
                        throw new IllegalStateException("Unable to search for database specification under " + docsRoot,
                                exception);
                    }
                }
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException("Database specification document not found among: "
                + java.util.Arrays.toString(candidates));
    }

    private static TypeExpectation typeExpectation(String sqlType, String marker) {
        Matcher sized = Pattern.compile("(VARCHAR|CHAR)\\((\\d+)\\)").matcher(sqlType);
        if (sized.matches()) {
            return new TypeExpectation(sized.group(1).equals("VARCHAR") ? "character varying" : "character",
                    Integer.valueOf(sized.group(2)), null, null, marker.equals("UNSPECIFIED") ? null : marker);
        }
        Matcher numeric = Pattern.compile("NUMERIC\\((\\d+),(\\d+)\\)").matcher(sqlType);
        if (numeric.matches()) {
            return new TypeExpectation("numeric", null, Integer.valueOf(numeric.group(1)),
                    Integer.valueOf(numeric.group(2)), marker.equals("UNSPECIFIED") ? null : marker);
        }
        String dataType = switch (sqlType) {
            case "UUID" -> "uuid";
            case "BIGINT" -> "bigint";
            case "BOOLEAN" -> "boolean";
            case "DATE" -> "date";
            case "INTEGER" -> "integer";
            case "JSONB" -> "jsonb";
            case "SMALLINT" -> "smallint";
            case "TEXT" -> "text";
            case "TIME" -> "time without time zone";
            case "TIMESTAMPTZ" -> "timestamp with time zone";
            default -> throw new IllegalArgumentException("Unmapped expected SQL type: " + sqlType);
        };
        return new TypeExpectation(dataType, null, null, null,
                marker.equals("UNSPECIFIED") ? null : marker);
    }

    @Test
    void applicationGeneratesUuidV4AndOwnsAuditTimestampLifecycle() throws Exception {
        Plan plan = new Plan();
        setField(plan, "name", "Batch Two Test Plan");
        setField(plan, "code", UUID.randomUUID().toString());
        setField(plan, "billingCycle", "MONTHLY");
        setField(plan, "price", new BigDecimal("99.0000"));
        setField(plan, "currencyCode", "INR");
        setField(plan, "trialDays", 0);
        setField(plan, "status", "ACTIVE");
        setField(plan, "modules", java.util.List.of());
        setField(plan, "gracePeriodDays", 0);

        Plan persisted = planRepository.saveAndFlush(plan);
        UUID generatedId = persisted.getId();
        Instant createdAt = persisted.getCreatedAt();
        Instant initialUpdatedAt = persisted.getUpdatedAt();

        assertThat(generatedId).isNotNull();
        assertThat(generatedId.version()).isEqualTo(4);
        assertThat(createdAt).isNotNull();
        assertThat(initialUpdatedAt).isNotNull();

        Feature feature = new Feature();
        setField(feature, "code", UUID.randomUUID().toString());
        setField(feature, "name", "Batch Two Test Feature");
        setField(feature, "status", "ACTIVE");
        Feature persistedFeature = featureRepository.saveAndFlush(feature);

        PlanFeature planFeature = new PlanFeature();
        setField(planFeature, "plan", persisted);
        setField(planFeature, "feature", persistedFeature);
        setField(planFeature, "enabled", true);
        PlanFeature persistedPlanFeature = planFeatureRepository.saveAndFlush(planFeature);

        assertThat(persistedFeature.getId()).isNotNull();
        assertThat(persistedFeature.getId().version()).isEqualTo(4);
        assertThat(persistedFeature.getCreatedAt()).isNotNull();
        assertThat(persistedFeature.getUpdatedAt()).isNotNull();
        assertThat(persistedPlanFeature.getId()).isNotNull();
        assertThat(persistedPlanFeature.getId().version()).isEqualTo(4);
        assertThat(persistedPlanFeature.getCreatedAt()).isNotNull();
        assertThat(persistedPlanFeature.getUpdatedAt()).isNotNull();

        waitUntilAfter(initialUpdatedAt);
        setField(persisted, "name", "Batch Two Test Plan Updated");
        Plan updated = planRepository.saveAndFlush(persisted);

        assertThat(updated.getCreatedAt()).isEqualTo(createdAt);
        assertThat(updated.getUpdatedAt()).isAfter(initialUpdatedAt);
    }

    @Test
    void approvedOrganizationAndBranchCodesUseTheirApprovedParentScopes() {
        UUID firstOrganizationId = insertOrganizationWithoutCompany("HOSPITAL-A");
        UUID secondOrganizationId = insertOrganizationWithoutCompany("HOSPITAL-B");

        assertThatThrownBy(() -> insertOrganizationWithoutCompany("HOSPITAL-A"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);

        UUID firstBranchId = insertBranch(firstOrganizationId, "MAIN");
        UUID secondBranchId = insertBranch(secondOrganizationId, "MAIN");

        assertThatThrownBy(() -> insertBranch(firstOrganizationId, "MAIN"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(firstBranchId).isNotEqualTo(secondBranchId);
    }

    private void assertNoColumnDefaults(String... tableNames) {
        for (String tableName : tableNames) {
            List<String> defaults = jdbcTemplate.queryForList("""
                    SELECT column_name || '=' || column_default
                    FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = ?
                      AND column_default IS NOT NULL
                      AND NOT ((table_name = 'branches' AND column_name = 'is_main_branch')
                           OR (table_name = 'branches' AND column_name = 'setup_status'
                               AND column_default = '''SETUP_COMPLETED''::character varying')
                           OR (table_name = 'organizations' AND column_name = 'registration_status'
                               AND column_default = '''COMPLETED''::character varying')
                           OR (table_name = 'organizations' AND column_name = 'hospital_setup_status'
                               AND column_default = '''SETUP_PENDING''::character varying')
                           OR (table_name = 'plans' AND column_name IN (
                               'modules', 'row_version', 'category', 'grace_period_days', 'storage_limit_gb')))
                    """, String.class, tableName);
            assertThat(defaults).as("defaults for %s", tableName).isEmpty();
        }
    }

    private void assertNoCheckConstraints(String... tableNames) {
        List<String> unexpectedChecks = jdbcTemplate.queryForList("""
                SELECT check_constraint.conname
                FROM pg_constraint check_constraint
                JOIN pg_class table_relation ON table_relation.oid = check_constraint.conrelid
                JOIN pg_namespace table_schema ON table_schema.oid = table_relation.relnamespace
                WHERE table_schema.nspname = current_schema()
                  AND table_relation.relname IN (%s)
                  AND check_constraint.contype = 'c'
                  AND check_constraint.conname NOT IN ('ck_users_account_status', 'chk_patient_estimated_age',
                       'ck_plans_monthly_visit_limit', 'ck_plans_user_limit', 'ck_ipd_assignment_tariff',
                       'rooms_capacity_check', 'chk_plans_duration_months_positive', 'ck_plans_category',
                       'ck_plans_discount_percent', 'ck_plans_grace_period_days', 'ck_plans_storage_limit_gb',
                       'ck_plans_tax_percent', 'ck_plans_yearly_visit_limit',
                       'chk_service_master_category', 'chk_spv_doctor_follow_up_validity',
                       'chk_spv_doctor_consultation_effective_dates',
                       'chk_appointment_follow_up_validity_snapshot',
                       'chk_consultation_follow_up_validity_snapshot',
                       'ck_patient_bills_appointment_scope',
                       'ck_patient_refunds_payment_bill',
                       'ck_patient_refunds_execution_method',
                       'ck_patient_refunds_executed_amount',
                       'ck_patient_refunds_execution_reference_length',
                       'ck_patient_refunds_execution_notes_length',
                       'ck_patient_payment_collections_type',
                       'ck_patient_payment_collections_total',
                       'ck_patient_payment_collections_currency',
                       'ck_patient_payments_collection_legacy_id',
                       'ck_patient_payments_successful_amount',
                       'ck_patients_registration_mode',
                       'chk_refresh_tokens_recovery_metadata',
                       'chk_refresh_tokens_session_protocol',
                       'chk_refresh_tokens_recovery_protocol',
                       'ck_hospital_settings_ipd_partial_grace_minutes')
                """.formatted(placeholders(tableNames.length)), String.class, (Object[]) tableNames);
        assertThat(unexpectedChecks).as("unexpected check constraints").isEmpty();
    }

    private void assertNoIndexesBeyondPrimaryAndUniqueConstraints(String... tableNames) {
        List<String> extraIndexes = jdbcTemplate.queryForList("""
                SELECT index_relation.relname
                FROM pg_index index_definition
                JOIN pg_class table_relation ON table_relation.oid = index_definition.indrelid
                JOIN pg_namespace table_schema ON table_schema.oid = table_relation.relnamespace
                JOIN pg_class index_relation ON index_relation.oid = index_definition.indexrelid
                LEFT JOIN pg_constraint owning_constraint
                    ON owning_constraint.conindid = index_definition.indexrelid
                   AND owning_constraint.contype IN ('p', 'u')
                WHERE table_schema.nspname = current_schema()
                  AND table_relation.relname IN (%s)
                  AND owning_constraint.oid IS NULL
                   AND index_relation.relname NOT IN ('uq_clinical_note_correction', 'uq_refresh_tokens_hash', 'ix_refresh_tokens_active_user', 'ix_audit_logs_tenant_time',
                       'uq_numbering_org_branch', 'uq_numbering_org', 'uq_numbering_branch', 'uq_numbering_global',
                       'uq_patient_gateway_reference', 'uq_patient_receipt_payment',
                       'uq_patient_receipts_payment',
                       'uq_patient_bills_appointment', 'idx_patient_payments_mixed_collection_id',
                       'idx_patient_refund_receipts_scope_issued',
                       'uq_branches_id_organization', 'uq_patients_id_organization',
                       'uq_appointments_scope', 'uq_patient_bills_id_patient', 'uq_patient_bills_id_scope',
                       'uq_patient_payments_id_bill', 'uq_patient_refunds_id_bill',
                       'uq_patient_receipts_scope_number',
                       'idx_patient_payments_bill', 'idx_patient_payment_transactions_payment',
                       'idx_patient_refunds_payment', 'idx_patient_payment_collections_scope_collected',
                       'idx_patient_payments_collection',
                       'idx_notifications_dispatch', 'idx_notifications_organization_created', 'idx_notification_logs_notification',
                       'ix_notifications_event_type',
                       'ix_subscriptions_organization_status', 'ix_subscriptions_branch_status',
                       'ix_subscriptions_organization_branch_null', 'uq_subscriptions_organization_active_scope',
                       'uq_subscriptions_organization_branch_active',
                       'uq_subscriptions_organization_scope_active',
                       'uq_subscriptions_branch_pending',
                       'uq_subscriptions_organization_pending',
                       'ix_subscriptions_pending_lookup',
                       'ix_consultations_previous', 'ix_consultation_follow_up_scope',
                       'ix_spv_doctor_new_effective', 'ix_spv_doctor_follow_up_effective',
                       'ix_users_account_status',
                       'ix_users_organization_account_status',
                       'ix_plans_status', 'uq_branches_organization_main_branch', 'uq_subscriptions_code',
                       'ix_branches_setup_status', 'ix_organizations_hospital_setup_status',
                       'uq_roles_platform_code', 'ix_refresh_tokens_active_absolute_expiry',
                       'ix_refresh_tokens_active_idle_expiry',
                       'uq_refresh_tokens_recovery_secret_hash',
                       'ix_refresh_tokens_recovery_expiry',
                       'uq_audit_logs_hospital_session_revoked',
                       'uq_audit_logs_cross_doctor_report_session',
                       'uq_roles_company_global_code',
                       'uq_roles_organization_code',
                       'uq_user_roles_user_role_active', 'idx_patients_organization_branch',
                       'ix_subscriptions_activation_requests', 'ix_plans_branch_scope',
                       'uq_beds_branch_number', 'uq_wards_branch_normalized_code',
                       'ix_beds_facility_setup', 'ix_rooms_facility_setup', 'ix_wards_facility_setup',
                       'ix_sample_types_org_deleted', 'ix_radiology_modalities_branch_deleted',
                       'ix_radiology_categories_org_deleted',
                       'ix_completed_consultation_follow_up', 'ix_opd_follow_up_patient',
                       'uq_patient_charge_lab_order_item', 'uq_patient_bill_item_lab_order_item',
                       'uq_radiology_order_charge', 'ix_ipd_assignments_timeline',
                       'ix_ipd_charge_admission', 'ix_service_masters_org_category',
                       'uq_ipd_effective_discharge_admission',
                       'uq_doctor_profiles_one_active_user',
                       'uq_ipd_active_admission_assignment',
                       'uq_ipd_active_bed_assignment')
                 """.formatted(placeholders(tableNames.length)), String.class, (Object[]) tableNames);
        assertThat(extraIndexes).isEmpty();
    }

    private void assertExactForeignKeyInventory() {
        List<ForeignKeyExpectation> actualForeignKeys = jdbcTemplate.query("""
                SELECT fk.conname,
                       child.relname AS child_table,
                       child_attribute.attname AS child_column,
                       parent.relname AS parent_table,
                       parent_attribute.attname AS parent_column,
                       fk.confdeltype,
                       fk.confupdtype,
                       fk.condeferrable
                FROM pg_constraint fk
                JOIN pg_class child ON child.oid = fk.conrelid
                JOIN pg_namespace child_schema ON child_schema.oid = child.relnamespace
                JOIN pg_class parent ON parent.oid = fk.confrelid
                JOIN unnest(fk.conkey) WITH ORDINALITY AS child_key(attribute_number, key_position)
                    ON TRUE
                JOIN pg_attribute child_attribute
                    ON child_attribute.attrelid = child.oid
                   AND child_attribute.attnum = child_key.attribute_number
                JOIN unnest(fk.confkey) WITH ORDINALITY AS parent_key(attribute_number, key_position)
                    ON parent_key.key_position = child_key.key_position
                JOIN pg_attribute parent_attribute
                    ON parent_attribute.attrelid = parent.oid
                   AND parent_attribute.attnum = parent_key.attribute_number
                WHERE fk.contype = 'f'
                  AND child_schema.nspname = current_schema()
                  AND child.relname IN ('organizations', 'branches', 'plans', 'features', 'plan_features')
                ORDER BY fk.conname, child_key.key_position
                """, (resultSet, rowNumber) -> new ForeignKeyExpectation(
                resultSet.getString("conname"),
                resultSet.getString("child_table"),
                resultSet.getString("child_column"),
                resultSet.getString("parent_table"),
                resultSet.getString("parent_column"),
                resultSet.getString("confdeltype"),
                resultSet.getString("confupdtype"),
                resultSet.getBoolean("condeferrable")));

        assertThat(actualForeignKeys).containsExactlyInAnyOrder(
                new ForeignKeyExpectation("fk_branches_organization", "branches", "organization_id",
                        "organizations", "id", "r", "r", false),
                new ForeignKeyExpectation("fk_plans_branch", "plans", "branch_id",
                        "branches", "id", "a", "a", false),
                new ForeignKeyExpectation("fk_plan_features_plan", "plan_features", "plan_id",
                        "plans", "id", "r", "r", false),
                new ForeignKeyExpectation("fk_plan_features_feature", "plan_features", "feature_id",
                        "features", "id", "r", "r", false));
    }

    private void assertUniqueConstraints() {
        assertUniqueConstraint("uq_branches_organization_code", "UNIQUE (organization_id, code)");
        assertUniqueConstraint("uq_features_code", "UNIQUE (code)");
        assertUniqueConstraint("uq_plan_features_plan_feature", "UNIQUE (plan_id, feature_id)");
        assertNoUniqueConstraintOn("gender_masters", "code");
        assertNoUniqueConstraintOn("doctor_profiles", "user_id");
    }

    private void assertNoUniqueConstraintOn(String table, String column) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM pg_constraint constraint_definition
                JOIN pg_class table_relation ON table_relation.oid = constraint_definition.conrelid
                JOIN pg_namespace table_schema ON table_schema.oid = table_relation.relnamespace
                JOIN unnest(constraint_definition.conkey) key_column(attnum) ON TRUE
                JOIN pg_attribute attribute ON attribute.attrelid = table_relation.oid
                    AND attribute.attnum = key_column.attnum
                WHERE table_schema.nspname = current_schema()
                  AND table_relation.relname = ?
                  AND attribute.attname = ?
                  AND constraint_definition.contype = 'u'
                """, Integer.class, table, column);
        assertThat(count).as("unique constraints involving %s.%s", table, column).isZero();
    }

    private void assertExplicitForeignKeyTargets() {
        List<String> targets = jdbcTemplate.queryForList("""
                SELECT child.relname || '.' || child_column.attname || '->' ||
                       parent.relname || '.' || parent_column.attname
                FROM pg_constraint fk
                JOIN pg_class child ON child.oid = fk.conrelid
                JOIN pg_namespace child_schema ON child_schema.oid = child.relnamespace
                JOIN pg_class parent ON parent.oid = fk.confrelid
                JOIN unnest(fk.conkey) WITH ORDINALITY child_key(attnum, position) ON TRUE
                JOIN unnest(fk.confkey) WITH ORDINALITY parent_key(attnum, position)
                    ON parent_key.position = child_key.position
                JOIN pg_attribute child_column ON child_column.attrelid = child.oid
                    AND child_column.attnum = child_key.attnum
                JOIN pg_attribute parent_column ON parent_column.attrelid = parent.oid
                    AND parent_column.attnum = parent_key.attnum
                WHERE fk.contype = 'f' AND child_schema.nspname = current_schema()
                ORDER BY 1
                """, String.class);
        assertThat(targets).containsExactlyInAnyOrder(
                "email_change_requests.user_id->users.id",
                "email_change_requests.initiating_admin_id->users.id",
                "branch_setup_steps.branch_id->branches.id",
                "email_delivery_attempts.email_outbox_id->email_outbox.id",
                "hospital_registration_steps.organization_id->organizations.id",
                "hospital_url_history.hospital_url_id->hospital_urls.id",
                "hospital_urls.organization_id->organizations.id",
                "notification_events.branch_id->branches.id",
                "notification_events.organization_id->organizations.id",
                "subscription_activations.subscription_id->subscriptions.id",
                // V131 Hospital Admin clinical catalog and profile storage.
                "clinical_equipment.organization_id->organizations.id",
                "clinical_equipment.branch_id->branches.id",
                "clinical_equipment.created_by->users.id",
                "user_profile_settings.user_id->users.id",
                "user_profile_settings.organization_id->organizations.id",
                "user_profile_settings.branch_id->branches.id",
                "branches.organization_id->organizations.id",
                "plan_features.plan_id->plans.id",
                "plan_features.feature_id->features.id",
                "subscriptions.organization_id->organizations.id",
                "subscriptions.branch_id->branches.id",
                "subscriptions.plan_id->plans.id",
                "user_credentials.user_id->users.id",
                "patients.gender_id->gender_masters.id",
                "patients.blood_group_id->blood_group_masters.id",
                "patients.updated_by->users.id",
                "patient_identity_reconciliation_audit.branch_id->branches.id",
                "patient_identity_reconciliation_audit.organization_id->organizations.id",
                "patient_identity_reconciliation_audit.patient_id->patients.id",
                "patient_identity_reconciliation_audit.updated_by->users.id",
                "clinical_notes.previous_note_id->clinical_notes.id",
                "password_reset_tokens.user_id->users.id",
                "user_mfa.user_id->users.id",
                "user_mfa_recovery_codes.user_mfa_id->user_mfa.id",
                "auth_mfa_challenges.user_id->users.id",
                // V201-V202 Care Template ownership, tenancy, and medicine linkage.
                "care_templates.organization_id->organizations.id",
                "care_templates.branch_id->branches.id",
                "care_templates.owner_user_id->users.id",
                "care_template_medicines.care_template_id->care_templates.id",
                "subscription_add_on_assignments.add_on_id->add_on_plans.id",
                "subscription_add_on_assignments.subscription_id->subscriptions.id",
                "break_glass_grants.user_id->users.id",
                "doctor_fee_effective_periods.organization_id->organizations.id",
                "doctor_fee_effective_periods.branch_id->branches.id",
                "doctor_fee_effective_periods.doctor_id->doctor_profiles.id",
                "doctor_fee_effective_periods.price_version_id->service_price_versions.id",
                "doctor_fee_effective_periods.created_by->users.id",
                "hospital_owner_invitations.organization_id->organizations.id",
                "hospital_owner_invitations.branch_id->branches.id",
                // V35 staff management.
                "staff_invitations.organization_id->organizations.id",
                "staff_invitations.branch_id->branches.id",
                "staff_invitations.user_id->users.id",
                "shift_definitions.organization_id->organizations.id",
                "shift_definitions.branch_id->branches.id",
                "staff_shifts.organization_id->organizations.id",
                "staff_shifts.branch_id->branches.id",
                "staff_shifts.user_id->users.id",
                "staff_shifts.shift_definition_id->shift_definitions.id",
                "staff_onboarding_checklists.user_id->users.id",
                "staff_document_metadata.document_id->documents.id",
                "staff_document_metadata.user_id->users.id",
                // V36 branch onboarding, visit metering and usage alerts.
                "branch_onboarding.organization_id->organizations.id",
                "branch_onboarding.branch_id->branches.id",
                "branch_onboarding.plan_id->plans.id",
                "branch_onboarding.subscription_id->subscriptions.id",
                "branch_onboarding.invitation_id->hospital_owner_invitations.id",
                "visit_usage_records.organization_id->organizations.id",
                "visit_usage_records.branch_id->branches.id",
                "visit_usage_records.subscription_id->subscriptions.id",
                "visit_usage_records.reversal_of->visit_usage_records.id",
                "owner_usage_alerts.organization_id->organizations.id",
                "owner_usage_alerts.branch_id->branches.id",
                "owner_usage_alerts.subscription_id->subscriptions.id",
                // V37 discharge clearances.
                "discharge_clearances.organization_id->organizations.id",
                "discharge_clearances.admission_id->admissions.id",
                // V146 discharge clearance history.
                "discharge_clearance_history.admission_id->admissions.id",
                "discharge_clearance_history.branch_id->branches.id",
                "discharge_clearance_history.clearance_id->discharge_clearances.id",
                "discharge_clearance_history.organization_id->organizations.id",
                // V148 covering doctor authorization and medical clearance decision history.
                "ipd_covering_doctor_authorization_history.actor_user_id->users.id",
                "ipd_covering_doctor_authorization_history.admission_id->admissions.id",
                "ipd_covering_doctor_authorization_history.authorization_id->ipd_covering_doctor_authorizations.id",
                "ipd_covering_doctor_authorization_history.branch_id->branches.id",
                "ipd_covering_doctor_authorization_history.doctor_profile_id->doctor_profiles.id",
                "ipd_covering_doctor_authorization_history.organization_id->organizations.id",
                "ipd_covering_doctor_authorizations.admission_id->admissions.id",
                "ipd_covering_doctor_authorizations.authorized_by_user_id->users.id",
                "ipd_covering_doctor_authorizations.branch_id->branches.id",
                "ipd_covering_doctor_authorizations.doctor_profile_id->doctor_profiles.id",
                "ipd_covering_doctor_authorizations.organization_id->organizations.id",
                "ipd_covering_doctor_authorizations.revoked_by_user_id->users.id",
                "ipd_medical_clearance_decisions.admission_id->admissions.id",
                "ipd_medical_clearance_decisions.branch_id->branches.id",
                "ipd_medical_clearance_decisions.clearance_id->discharge_clearances.id",
                "ipd_medical_clearance_decisions.covering_authorization_id->ipd_covering_doctor_authorizations.id",
                "ipd_medical_clearance_decisions.doctor_profile_id->doctor_profiles.id",
                "ipd_medical_clearance_decisions.organization_id->organizations.id",
                "ipd_medical_clearance_decisions.previous_decision_id->ipd_medical_clearance_decisions.id",
                // V137 facility setup visibility.
                "facility_setup_batches.branch_id->branches.id",
                "beds.facility_setup_id->facility_setup_batches.id",
                "rooms.facility_setup_id->facility_setup_batches.id",
                "wards.facility_setup_id->facility_setup_batches.id",
                "consultations.previous_consultation_id->consultations.id",
                "consultation_investigations.consultation_id->consultations.id",
                "appointments.consultation_fee_version_id->service_price_versions.id",
                "bed_assignments.ipd_tariff_version_id->service_price_versions.id",
                "branch_onboarding.recommended_plan_id->plans.id",
                "doctor_fee_operation_rows.operation_id->doctor_fee_operations.id",
                "ipd_admission_deposit_requirements.admission_id->admissions.id",
                "ipd_admission_deposit_requirements.price_version_id->service_price_versions.id",
                "ipd_admission_pricing.admission_id->admissions.id",
                "ipd_admission_pricing.branch_id->branches.id",
                "ipd_admission_pricing.organization_id->organizations.id",
                "ipd_admission_pricing.tariff_version_id->service_price_versions.id",
                "ipd_charge_sources.admission_id->admissions.id",
                "ipd_charge_sources.patient_charge_id->patient_charges.id",
                "ipd_financial_entries.actor_id->users.id",
                "ipd_financial_entries.admission_id->admissions.id",
                "ipd_financial_entries.patient_bill_id->patient_bills.id",
                "ipd_financial_review_requests.admission_id->admissions.id",
                "ipd_package_activations.accommodation_tariff_version_id->service_price_versions.id",
                "ipd_package_activations.actor_id->users.id",
                "ipd_package_activations.admission_id->admissions.id",
                "ipd_package_activations.branch_id->branches.id",
                "ipd_package_activations.clinical_confirmation_id->ipd_package_clinical_confirmations.id",
                "ipd_package_activations.coverage_version_id->ipd_package_coverage_versions.id",
                "ipd_package_activations.definition_version_id->ipd_package_versions.id",
                "ipd_package_activations.organization_id->organizations.id",
                "ipd_package_activations.package_id->ipd_packages.id",
                "ipd_package_activations.price_version_id->service_price_versions.id",
                "ipd_package_adjustment_decisions.actor_id->users.id",
                "ipd_package_adjustment_decisions.request_id->ipd_package_adjustment_requests.id",
                "ipd_package_adjustment_requests.activation_id->ipd_package_activations.id",
                "ipd_package_adjustment_requests.actor_id->users.id",
                "ipd_package_adjustment_requests.clinical_confirmation_id->ipd_package_clinical_confirmations.id",
                "ipd_package_adjustment_requests.replacement_package_id->ipd_packages.id",
                "ipd_package_clinical_confirmations.actor_id->users.id",
                "ipd_package_clinical_confirmations.admission_id->admissions.id",
                "ipd_package_clinical_confirmations.definition_version_id->ipd_package_versions.id",
                "ipd_package_clinical_confirmations.package_id->ipd_packages.id",
                "ipd_package_consumption.activation_id->ipd_package_activations.id",
                "ipd_package_consumption.tariff_version_id->service_price_versions.id",
                "ipd_package_coverage_versions.actor_id->users.id",
                "ipd_package_coverage_versions.definition_version_id->ipd_package_versions.id",
                "ipd_package_coverage_versions.package_id->ipd_packages.id",
                "ipd_package_service_deliveries.actor_id->users.id",
                "ipd_package_service_deliveries.admission_id->admissions.id",
                "ipd_package_version_services.package_version_id->ipd_package_versions.id",
                "ipd_package_categories.branch_id->branches.id",
                "ipd_package_categories.created_by->users.id",
                "ipd_package_categories.organization_id->organizations.id",
                "ipd_package_versions.package_category_id->ipd_package_categories.id",
                "ipd_package_versions.department_id->departments.id",
                "ipd_package_versions.package_id->ipd_packages.id",
                "ipd_payer_versions.actor_id->users.id",
                "ipd_payer_versions.admission_id->admissions.id",
                "ipd_price_operation_rows.base_version_id->service_price_versions.id",
                "ipd_price_operation_rows.branch_id->branches.id",
                "ipd_price_operation_rows.definition_version_id->ipd_package_versions.id",
                "ipd_price_operation_rows.operation_id->ipd_price_operations.id",
                "ipd_price_operations.actor_id->users.id",
                "ipd_price_operations.organization_id->organizations.id",
                "ipd_tax_versions.actor_id->users.id",
                "ipd_tax_versions.branch_id->branches.id",
                "ipd_tax_versions.organization_id->organizations.id",
                "lab_billing_service_links.branch_id->branches.id",
                "lab_billing_service_links.service_id->service_masters.id",
                "lab_billing_service_links.test_id->lab_test_masters.id",
                "lab_discounts.branch_id->branches.id",
                "lab_discounts.created_by->users.id",
                "lab_discounts.organization_id->organizations.id",
                "lab_order_items.pricing_version_id->service_price_versions.id",
                "lab_package_composition_items.composition_version_id->lab_package_composition_versions.id",
                "lab_package_composition_items.test_id->lab_test_masters.id",
                "lab_package_composition_versions.created_by->users.id",
                "lab_package_composition_versions.package_id->lab_packages.id",
                "lab_package_prices.branch_id->branches.id",
                "lab_package_prices.composition_version_id->lab_package_composition_versions.id",
                "lab_package_prices.created_by->users.id",
                "lab_package_prices.organization_id->organizations.id",
                "lab_package_prices.package_id->lab_packages.id",
                "lab_packages.created_by->users.id",
                "lab_packages.organization_id->organizations.id",
                "lab_packages.updated_by->users.id",
                "lab_tax_rules.branch_id->branches.id",
                "lab_tax_rules.created_by->users.id",
                "lab_tax_rules.organization_id->organizations.id",
                "lab_test_categories.created_by->users.id",
                "lab_test_categories.organization_id->organizations.id",
                "lab_test_masters.billing_unit_id->lab_billing_units.id",
                "lab_test_masters.branch_id->branches.id",
                "lab_test_masters.category_id->lab_test_categories.id",
                "lab_test_masters.created_by->users.id",
                "lab_test_masters.updated_by->users.id",
                "laboratory_package_price_operations.actor_id->users.id",
                "laboratory_package_price_operations.base_version_id->lab_package_prices.id",
                "laboratory_package_price_operations.branch_id->branches.id",
                "laboratory_package_price_operations.composition_version_id->lab_package_composition_versions.id",
                "laboratory_package_price_operations.effective_base_version_id->lab_package_prices.id",
                "laboratory_package_price_operations.organization_id->organizations.id",
                "laboratory_package_price_operations.package_id->lab_packages.id",
                "laboratory_package_price_operations.published_version_id->lab_package_prices.id",
                "laboratory_price_operation_rows.base_version_id->service_price_versions.id",
                "laboratory_price_operation_rows.branch_id->branches.id",
                "laboratory_price_operation_rows.effective_base_version_id->service_price_versions.id",
                "laboratory_price_operation_rows.operation_id->laboratory_price_operations.id",
                "laboratory_price_operation_rows.test_id->lab_test_masters.id",
                "laboratory_price_operations.actor_id->users.id",
                "laboratory_price_operations.organization_id->organizations.id",
                "notification_inbox_state.organization_id->organizations.id",
                "notification_user_clear_state.notification_id->notifications.id",
                "notification_user_clear_state.organization_id->organizations.id",
                "notification_user_read_state.notification_id->notifications.id",
                "notification_user_read_state.organization_id->organizations.id",
                "patient_bill_items.laboratory_order_item_id->lab_order_items.id",
                // V165 patient billing referential and tenant-scope constraints.
                "patient_bills.organization_id->organizations.id",
                "patient_bills.branch_id->branches.id",
                "patient_bills.branch_id->branches.id",
                "patient_bills.organization_id->branches.organization_id",
                "patient_bills.patient_id->patients.id",
                "patient_bills.patient_id->patients.id",
                "patient_bills.organization_id->patients.organization_id",
                "patient_bills.appointment_id->appointments.id",
                "patient_bills.organization_id->appointments.organization_id",
                "patient_bills.branch_id->appointments.branch_id",
                "patient_bills.patient_id->appointments.patient_id",
                "patient_payments.patient_bill_id->patient_bills.id",
                "patient_payments.patient_bill_id->patient_bills.id",
                "patient_payments.patient_id->patient_bills.patient_id",
                "patient_payment_transactions.patient_payment_id->patient_payments.id",
                "patient_refunds.patient_payment_id->patient_payments.id",
                "patient_refunds.patient_payment_id->patient_payments.id",
                "patient_refunds.patient_bill_id->patient_bills.id",
                "patient_refunds.patient_bill_id->patient_payments.patient_bill_id",
                "patient_receipts.patient_payment_id->patient_payments.id",
                "patient_receipts.patient_payment_id->patient_payments.id",
                "patient_receipts.patient_bill_id->patient_payments.patient_bill_id",
                "patient_receipts.patient_bill_id->patient_bills.id",
                "patient_receipts.organization_id->patient_bills.organization_id",
                "patient_receipts.branch_id->patient_bills.branch_id",
                "patient_refund_receipts.patient_refund_id->patient_refunds.id",
                "patient_refund_receipts.patient_bill_id->patient_refunds.patient_bill_id",
                "patient_refund_receipts.patient_bill_id->patient_bills.id",
                "patient_refund_receipts.organization_id->patient_bills.organization_id",
                "patient_refund_receipts.branch_id->patient_bills.branch_id",
                "patient_refund_receipts.organization_id->organizations.id",
                "patient_refund_receipts.branch_id->branches.id",
                // V166 collection parent and scoped tender relationships.
                "patient_payment_collections.patient_bill_id->patient_bills.id",
                "patient_payment_collections.organization_id->patient_bills.organization_id",
                "patient_payment_collections.branch_id->patient_bills.branch_id",
                "patient_payment_collections.patient_bill_id->patient_bills.id",
                "patient_payment_collections.patient_id->patient_bills.patient_id",
                "patient_payments.patient_payment_collection_id->patient_payment_collections.id",
                "patient_payments.patient_bill_id->patient_payment_collections.patient_bill_id",
                "patient_payments.currency_code->patient_payment_collections.currency_code",
                "patient_payments.patient_payment_collection_id->patient_payment_collections.id",
                "patient_payments.patient_bill_id->patient_payment_collections.patient_bill_id",
                "patient_payments.patient_id->patient_payment_collections.patient_id",
                "patient_payments.currency_code->patient_payment_collections.currency_code",
                // V167 refund-balance serialization and referential integrity.
                "patient_payment_refund_balances.patient_payment_id->patient_payments.id",
                "patient_charges.laboratory_order_item_id->lab_order_items.id",
                "patient_charges.laboratory_pricing_version_id->service_price_versions.id",
                "patient_charges.radiology_order_id->radiology_orders.id",
                "patient_charges.radiology_pricing_version_id->service_price_versions.id",
                "patient_tax_records.ipd_tax_version_id->ipd_tax_versions.id",
                "plans.branch_id->branches.id",
                "radiology_price_operation_rows.base_version_id->service_price_versions.id",
                "radiology_price_operation_rows.branch_id->branches.id",
                "radiology_price_operation_rows.operation_id->radiology_price_operations.id",
                "radiology_price_operation_rows.procedure_id->radiology_procedures.id",
                "radiology_price_operations.actor_id->users.id",
                "radiology_price_operations.organization_id->organizations.id",
                "radiology_procedures.modality_id->radiology_modalities.id",
                "radiology_procedures.branch_id->branches.id",
                "service_price_versions.ipd_definition_version_id->ipd_package_versions.id",
                "staff_creation_requests.created_by->users.id",
                "staff_creation_requests.organization_id->organizations.id",
                "staff_professional_details.branch_id->branches.id",
                "staff_professional_details.organization_id->organizations.id",
                "staff_professional_details.user_id->users.id",
                "subscriptions.activation_requested_by->users.id",
                // V127/V128 service catalog and branch configuration relationships.
                "bed_custom_option_selections.bed_id->beds.id",
                "bed_custom_option_selections.custom_option_id->branch_custom_options.id",
                "branch_custom_options.branch_id->branches.id",
                "branch_custom_options.created_by->users.id",
                "branch_custom_options.organization_id->organizations.id",
                "branch_service_assignments.assigned_by->users.id",
                "branch_service_assignments.branch_id->branches.id",
                "branch_service_assignments.organization_id->organizations.id",
                "branch_service_assignments.service_id->service_masters.id",
                "room_custom_option_selections.custom_option_id->branch_custom_options.id",
                "room_custom_option_selections.room_id->rooms.id",
                "service_audit_logs.service_id->service_masters.id",
                "service_custom_option_selections.custom_option_id->branch_custom_options.id",
                "service_custom_option_selections.service_id->service_masters.id",
                "service_custom_values.service_id->service_masters.id",
                "ward_custom_option_selections.custom_option_id->branch_custom_options.id",
                "ward_custom_option_selections.ward_id->wards.id");
    }

    private void assertUniqueConstraint(String constraintName, String expectedDefinition) {
        String definition = jdbcTemplate.queryForObject("""
                SELECT pg_get_constraintdef(oid)
                FROM pg_constraint
                WHERE conname = ? AND contype = 'u'
                """, String.class, constraintName);
        assertThat(definition).isEqualTo(expectedDefinition);
    }

    private void setField(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private UUID insertOrganizationWithoutCompany(String code) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update("""
                INSERT INTO organizations (id, name, code, slug, email, timezone,
                                           currency_code, status, created_at, updated_at)
                VALUES (?, 'Test Hospital', ?, ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                """, id, code, id + "-slug", id + "@example.test", now, now);
        return id;
    }

    private UUID insertBranch(UUID organizationId, String code) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update("""
                INSERT INTO branches (id, organization_id, name, code, timezone,
                                      status, created_at, updated_at)
                VALUES (?, ?, 'Main Branch', ?, 'UTC', 'ACTIVE', ?, ?)
                """, id, organizationId, code, now, now);
        return id;
    }

    private static String[] batchOneAndTwoTables() {
        return new String[]{"organizations", "branches", "plans", "features", "plan_features"};
    }

    private static String placeholders(int count) {
        return String.join(", ", java.util.Collections.nCopies(count, "?"));
    }

    private void waitUntilAfter(Instant timestamp) {
        Instant deadline = Instant.now().plusSeconds(1);
        while (!Instant.now().isAfter(timestamp)) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("System clock did not advance before the entity update.");
            }
            Thread.onSpinWait();
        }
    }

    private record TypeExpectation(String dataType, Integer length, Integer precision, Integer scale, String marker) {
    }

    private record ForeignKeyExpectation(
            String constraintName,
            String childTable,
            String childColumn,
            String parentTable,
            String parentColumn,
            String deleteAction,
            String updateAction,
            boolean deferrable) {
    }
}

