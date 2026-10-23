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

import com.hms.roles.superadmin.company.entity.Company;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
@SpringBootTest(properties = {
        "logging.level.com.hms=INFO",
        "management.endpoint.health.show-details=always",
        "spring.jpa.hibernate.ddl-auto=validate"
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
    private CompanyRepository companyRepository;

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

    private void assertCompleteCanonicalCatalog() throws Exception {
        Path specificationPath = firstExisting(
                Path.of("..", "docs", "HMS_SaaS_backend_5_Documents",
                        "02-Database-Specification-103-Tables", "Database-Specification-103-Tables.md"),
                Path.of("docs", "HMS_SaaS_backend_5_Documents",
                        "02-Database-Specification-103-Tables", "Database-Specification-103-Tables.md"),
                Path.of("..", "docs", "02-Database-Specification-103-Tables",
                        "Database-Specification-103-Tables.md"),
                Path.of("docs", "02-Database-Specification-103-Tables",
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
        // V35: login-account lifecycle state kept separate from employment status.
        expected.get("users").put("account_status", typeExpectation("VARCHAR(30)", "YES"));
        // V41: globally unique tenant-host routing identity.
        expected.get("organizations").put("slug", typeExpectation("VARCHAR(63)", "UNSPECIFIED"));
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
        // Backend reporting/export adds a durable export job table outside the 103-table catalog.
        String[] canonicalTables = expected.keySet().toArray(String[]::new);

        Set<String> approvedExtensionTables = Set.of(
                "idempotency_records", "report_exports", "password_reset_tokens", "user_mfa",
                "user_mfa_recovery_codes", "break_glass_grants", "hospital_owner_invitations",
                "staff_invitations", "shift_definitions", "staff_shifts", "staff_onboarding_checklists",
                "staff_document_metadata", "branch_onboarding", "owner_usage_alerts", "visit_usage_records",
                "admission_requests", "admission_request_status_history", "doctor_admission_advice",
                "discharge_clearances", "bed_transfer_requests", "attendant_passes", "receptionist_tasks",
                "shift_handovers", "service_price_versions", "patient_family_relationships");
        Set<String> allApplicationTables = new java.util.TreeSet<>(jdbcTemplate.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                  AND table_name <> 'flyway_schema_history'
                """, String.class));
        assertThat(allApplicationTables).containsAll(approvedExtensionTables);

        Set<String> actualTables = new java.util.TreeSet<>(jdbcTemplate.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                  AND table_name NOT IN ('flyway_schema_history', 'idempotency_records', 'report_exports',
                      'password_reset_tokens', 'user_mfa', 'user_mfa_recovery_codes', 'break_glass_grants',
                      'hospital_owner_invitations', 'staff_invitations', 'shift_definitions', 'staff_shifts',
                      'staff_onboarding_checklists', 'staff_document_metadata', 'branch_onboarding',
                      'owner_usage_alerts', 'visit_usage_records', 'admission_requests',
                      'admission_request_status_history', 'doctor_admission_advice', 'discharge_clearances',
                      'bed_transfer_requests', 'attendant_passes', 'receptionist_tasks', 'shift_handovers',
                      'service_price_versions', 'patient_family_relationships')
                """, String.class));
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
                    .containsExactlyInAnyOrderElementsOf(table.getValue().keySet());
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
                // V49 permits receptionist registration without a last name.
                if (table.getKey().equals("patients") && column.getKey().equals("last_name")) {
                    approvedNullability = Boolean.TRUE;
                }
                if (approvedNullability != null) {
                    assertThat(actual.get("is_nullable")).as("nullability %s.%s", table.getKey(), column.getKey())
                            .isEqualTo(approvedNullability ? "YES" : "NO");
                }
                if (column.getKey().equals("id") || Set.of(
                        "companies", "organizations", "branches", "plans", "features", "plan_features")
                        .contains(table.getKey())) {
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
                  AND table_relation.relname NOT IN ('flyway_schema_history', 'idempotency_records', 'report_exports',
                      'password_reset_tokens', 'user_mfa', 'user_mfa_recovery_codes', 'break_glass_grants',
                      'hospital_owner_invitations', 'staff_invitations', 'shift_definitions', 'staff_shifts',
                      'staff_onboarding_checklists', 'staff_document_metadata', 'branch_onboarding',
                      'owner_usage_alerts', 'visit_usage_records', 'admission_requests',
                      'admission_request_status_history', 'doctor_admission_advice', 'discharge_clearances',
                      'bed_transfer_requests', 'attendant_passes', 'receptionist_tasks', 'shift_handovers',
                      'service_price_versions', 'patient_family_relationships')
                """, String.class);
        assertThat(primaryKeys).containsExactlyInAnyOrderElementsOf(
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
        Company company = persistCompany();
        Plan plan = new Plan();
        setField(plan, "company", company);
        setField(plan, "name", "Batch Two Test Plan");
        setField(plan, "code", UUID.randomUUID().toString());
        setField(plan, "billingCycle", "MONTHLY");
        setField(plan, "price", new BigDecimal("99.0000"));
        setField(plan, "currencyCode", "INR");
        setField(plan, "trialDays", 0);
        setField(plan, "status", "ACTIVE");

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
        UUID firstCompanyId = insertCompany("COMPANY-" + UUID.randomUUID());
        UUID secondCompanyId = insertCompany("COMPANY-" + UUID.randomUUID());

        UUID firstOrganizationId = insertOrganization(firstCompanyId, "HOSPITAL");
        UUID secondOrganizationId = insertOrganization(secondCompanyId, "HOSPITAL");

        assertThatThrownBy(() -> insertOrganization(firstCompanyId, "HOSPITAL"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);

        UUID firstBranchId = insertBranch(firstOrganizationId, "MAIN");
        UUID secondBranchId = insertBranch(secondOrganizationId, "MAIN");

        assertThatThrownBy(() -> insertBranch(firstOrganizationId, "MAIN"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(firstBranchId).isNotEqualTo(secondBranchId);
    }

    private void assertNoColumnDefaults(String... tableNames) {
        for (String tableName : tableNames) {
            Integer defaults = jdbcTemplate.queryForObject("""
                    SELECT count(*)
                    FROM information_schema.columns
                    WHERE table_schema = current_schema()
                      AND table_name = ?
                      AND column_default IS NOT NULL
                    """, Integer.class, tableName);
            assertThat(defaults).as("defaults for %s", tableName).isZero();
        }
    }

    private void assertNoCheckConstraints(String... tableNames) {
        Integer checks = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM pg_constraint check_constraint
                JOIN pg_class table_relation ON table_relation.oid = check_constraint.conrelid
                JOIN pg_namespace table_schema ON table_schema.oid = table_relation.relnamespace
                WHERE table_schema.nspname = current_schema()
                  AND table_relation.relname IN (%s)
                  AND check_constraint.contype = 'c'
                  AND check_constraint.conname NOT IN ('ck_users_account_status', 'chk_patient_estimated_age')
                """.formatted(placeholders(tableNames.length)), Integer.class, (Object[]) tableNames);
        assertThat(checks).isZero();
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
                       'idx_notifications_dispatch', 'idx_notifications_organization_created', 'idx_notification_logs_notification',
                       'ix_notifications_event_type',
                       'ix_subscriptions_organization_status', 'ix_subscriptions_branch_status',
                       'ix_subscriptions_organization_branch_null', 'uq_subscriptions_organization_active_scope',
                       'uq_subscriptions_organization_branch_active',
                       'uq_subscriptions_organization_scope_active',
                       'uq_subscriptions_branch_pending',
                       'uq_subscriptions_organization_pending',
                       'ix_subscriptions_pending_lookup',
                       'ix_consultations_previous',
                       'ix_users_account_status',
                       'ix_users_organization_account_status',
                       'uq_roles_company_global_code',
                       'uq_roles_organization_code',
                       'uq_user_roles_user_role_active', 'idx_patients_organization_branch')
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
                  AND child.relname IN ('companies', 'organizations', 'branches', 'plans', 'features', 'plan_features')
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
                new ForeignKeyExpectation("fk_organizations_company", "organizations", "company_id",
                        "companies", "id", "r", "r", false),
                new ForeignKeyExpectation("fk_branches_organization", "branches", "organization_id",
                        "organizations", "id", "r", "r", false),
                new ForeignKeyExpectation("fk_plans_company", "plans", "company_id",
                        "companies", "id", "r", "r", false),
                new ForeignKeyExpectation("fk_plan_features_plan", "plan_features", "plan_id",
                        "plans", "id", "r", "r", false),
                new ForeignKeyExpectation("fk_plan_features_feature", "plan_features", "feature_id",
                        "features", "id", "r", "r", false));
    }

    private void assertUniqueConstraints() {
        assertUniqueConstraint("uq_companies_code", "UNIQUE (code)");
        assertUniqueConstraint("uq_organizations_company_code", "UNIQUE (company_id, code)");
        assertUniqueConstraint("uq_branches_organization_code", "UNIQUE (organization_id, code)");
        assertUniqueConstraint("uq_plans_company_code", "UNIQUE (company_id, code)");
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
                "organizations.company_id->companies.id",
                "branches.organization_id->organizations.id",
                "plans.company_id->companies.id",
                "plan_features.plan_id->plans.id",
                "plan_features.feature_id->features.id",
                "subscriptions.organization_id->organizations.id",
                "subscriptions.branch_id->branches.id",
                "subscriptions.plan_id->plans.id",
                "user_credentials.user_id->users.id",
                "patients.gender_id->gender_masters.id",
                "patients.blood_group_id->blood_group_masters.id",
                "clinical_notes.previous_note_id->clinical_notes.id",
                "password_reset_tokens.user_id->users.id",
                "user_mfa.user_id->users.id",
                "user_mfa_recovery_codes.user_mfa_id->user_mfa.id",
                "break_glass_grants.user_id->users.id",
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
                // V37 receptionist workflows.
                "admission_requests.organization_id->organizations.id",
                "admission_requests.branch_id->branches.id",
                "admission_requests.patient_id->patients.id",
                "admission_requests.doctor_id->doctor_profiles.id",
                "admission_request_status_history.admission_request_id->admission_requests.id",
                "doctor_admission_advice.organization_id->organizations.id",
                "doctor_admission_advice.patient_id->patients.id",
                "doctor_admission_advice.doctor_id->doctor_profiles.id",
                "discharge_clearances.organization_id->organizations.id",
                "discharge_clearances.admission_id->admissions.id",
                "bed_transfer_requests.organization_id->organizations.id",
                "bed_transfer_requests.admission_id->admissions.id",
                "attendant_passes.organization_id->organizations.id",
                "attendant_passes.admission_id->admissions.id",
                "attendant_passes.patient_id->patients.id",
                "receptionist_tasks.organization_id->organizations.id",
                "receptionist_tasks.patient_id->patients.id",
                "shift_handovers.organization_id->organizations.id",
                "consultations.previous_consultation_id->consultations.id",
                "patient_family_relationships.created_by->users.id",
                "patient_family_relationships.organization_id->organizations.id",
                "patient_family_relationships.patient_id->patients.id",
                "patient_family_relationships.related_patient_id->patients.id");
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

    private Company persistCompany() throws ReflectiveOperationException {
        Company company = new Company();
        setField(company, "name", "Batch Two Test Company");
        setField(company, "code", UUID.randomUUID().toString());
        setField(company, "email", "batch-two-test@example.test");
        setField(company, "timezone", "UTC");
        setField(company, "currencyCode", "INR");
        setField(company, "status", "ACTIVE");
        return companyRepository.saveAndFlush(company);
    }

    private UUID insertCompany(String code) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update("""
                INSERT INTO companies (id, name, code, email, timezone, currency_code,
                                       status, created_at, updated_at)
                VALUES (?, 'Test Company', ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                """, id, code, id + "@example.test", now, now);
        return id;
    }

    private UUID insertOrganization(UUID companyId, String code) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update("""
                INSERT INTO organizations (id, company_id, name, code, email, timezone,
                                           currency_code, status, created_at, updated_at)
                VALUES (?, ?, 'Test Hospital', ?, ?, 'UTC', 'INR', 'ACTIVE', ?, ?)
                """, id, companyId, code, id + "@example.test", now, now);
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
        return new String[]{"companies", "organizations", "branches", "plans", "features", "plan_features"};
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
