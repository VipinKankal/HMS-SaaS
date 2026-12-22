package com.hms.modules.ipd;

import com.hms.modules.pricing.service.*;
import com.hms.modules.ipd.service.*;
import com.hms.common.exception.*;
import com.hms.security.AuthenticatedUser;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN",
        "hms.pricing.notification-initial-delay-ms=3600000" })
@EnabledIf("databaseAvailable")
class IpdPricingPostgresTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        PostgresTestDatabase.configure(r);
    }

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @Autowired
    IpdPricingService pricing;
    @Autowired
    IpdBillingService billing;
    @Autowired
    IpdBillingIdentities billingIdentities;
    @Autowired
    IpdBillPolicy billPolicy;
    @Autowired
    com.hms.modules.patientbilling.repository.PatientChargeRepository patientCharges;
    @Autowired
    IpdFinancialService finance;
    @Autowired
    IpdPricingAnalytics analytics;
    @Autowired
    IpdPricingNotifications notifications;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    jakarta.persistence.EntityManagerFactory entityManagers;
    @Autowired
    AdmissionService admissions;
    @Autowired
    com.hms.modules.patientbilling.service.PatientBillService bills;
    @Autowired
    com.hms.modules.patientbilling.service.PatientPaymentService payments;
    @Autowired
    com.hms.modules.patientbilling.service.PatientRefundService refunds;
    @Autowired
    com.hms.modules.ipdpackage.service.IpdPackageActivationService packages;
    @Autowired
    com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage packageServices;
    @Autowired
    com.hms.modules.ipdpackage.service.IpdPackageService packageCatalogService;
    @Autowired
    com.hms.modules.ipdpackage.service.IpdPackageAccommodation packageAccommodation;
    @Autowired
    com.hms.modules.ipd.controller.IpdEffectivePricingController effectivePrices;
    UUID org, branch, user, patient, ward, room, bed, admission;

    @BeforeEach
    void setup() {
        org = UUID.randomUUID();
        branch = UUID.randomUUID();
        user = UUID.randomUUID();
        patient = UUID.randomUUID();
        ward = UUID.randomUUID();
        room = UUID.randomUUID();
        bed = UUID.randomUUID();
        admission = UUID.randomUUID();
        jdbc.update(
                "insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values(?, 'IPD Hospital', ?, ?, ?,'Asia/Kolkata','INR','ACTIVE',now(),now())",
                org, org.toString(), org.toString().replace("-", ""), org + "@invalid.test");
        jdbc.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'IPD Branch',?,'Asia/Kolkata','ACTIVE',now(),now())",
                branch, org, branch.toString());
        jdbc.update(
                "insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'IPD','Owner',?,'ACTIVE','ACTIVE',now(),now())",
                user, org, user + "@invalid.test");
        jdbc.update("""
                insert into facility_setup_batches(id,branch_id,setup_status,created_by,completed_at,completed_by)
                values(?,?,'SETUP_COMPLETED',?,now(),?)
                """, branch, branch, user, user);
        jdbc.update(
                "insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,?,'IPD','Patient','ACTIVE',now(),now())",
                patient, org, branch, patient.toString());
        jdbc.update(
                "insert into wards(id,organization_id,branch_id,name,code,ward_type,status,facility_setup_id,created_at,updated_at) values(?,?,?,'General','GEN','GENERAL','ACTIVE',?,now(),now())",
                ward, org, branch, branch);
        jdbc.update(
                "insert into rooms(id,organization_id,branch_id,ward_id,room_number,room_type,status,capacity,facility_setup_id,created_at,updated_at) values(?,?,?,?,?,'GENERAL','ACTIVE',1,?,now(),now())",
                room, org, branch, ward, "G-101", branch);
        jdbc.update(
                "insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at) values(?,?,?,?,?,?,'STANDARD','AVAILABLE',true,?,now(),now())",
                bed, org, branch, ward, room, "B1", branch);
        authenticate("HOSPITAL_OWNER", org, branch);
    }

    void authenticate(String role, UUID tenant, UUID scope) {
        authenticate(role, tenant, scope, Set.of(
                "PATIENT_BILL_VIEW", "PATIENT_CHARGE_CREATE", "PATIENT_PAYMENT_CREATE",
                "IPD_BILLING_CLEARANCE_APPROVE", "PATIENT_BILL_CREATE",
                "PATIENT_REFUND_EXECUTE", "PATIENT_REFUND_NON_CONSULTATION_APPROVE",
                "PATIENT_REFUND_NON_CONSULTATION_PROCESS", "PATIENT_REFUND_NON_CONSULTATION_REQUEST",
                "IPD_PACKAGE_ACTIVATE", "IPD_ADMISSION_CREATE", "IPD_BED_ASSIGN", "IPD_VIEW"));
    }

    void authenticate(String role, UUID tenant, UUID scope, Set<String> permissions) {
        var principal = new AuthenticatedUser(user, tenant, scope, Set.of(role),
                permissions, 0);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    IpdPricingService.Row row(String kind, UUID id, UUID scope, String amount, Instant at, UUID base) {
        return new IpdPricingService.Row(kind, id, scope, new BigDecimal(amount), at, "Approved IPD tariff", base,
                null);
    }

    void publish(IpdPricingService.Row row, String mode) {
        var p = pricing.preview(new IpdPricingService.Batch(mode, List.of(row)));
        assertThat(p.valid()).as(p.toString()).isTrue();
        pricing.publish(p.operationId());
    }

    @Test
    void validatesAllMappingsAndPackageVersionSchema() {
        assertThat(jdbc.queryForObject(
                "select data_type from information_schema.columns where table_name='ipd_packages' and column_name='row_version'",
                String.class)).isEqualTo("bigint");
        assertThat(jdbc.queryForObject(
                "select is_nullable from information_schema.columns where table_name='ipd_packages' and column_name='row_version'",
                String.class)).isEqualTo("NO");
        assertThat(jdbc.queryForObject(
                "select column_default from information_schema.columns where table_name='ipd_packages' and column_name='row_version'",
                String.class)).isEqualTo("0");
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version='74' and success",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select max(version::integer) from flyway_schema_history where success",
                Integer.class)).isGreaterThanOrEqualTo(81);
    }

    @Test
    void packageRowVersionRejectsAStaleJpaUpdate() {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "insert into ipd_packages(id,organization_id,branch_id,code,catalog_status,created_by) values(?,?,?,'LOCK_TEST','DRAFT',?)",
                id, org, branch, user);
        try (var first = entityManagers.createEntityManager(); var second = entityManagers.createEntityManager()) {
            first.getTransaction().begin();
            second.getTransaction().begin();
            var winner = first.find(com.hms.modules.ipdpackage.entity.IpdPackage.class, id);
            var stale = second.find(com.hms.modules.ipdpackage.entity.IpdPackage.class, id);
            winner.setCatalogStatus("ACTIVE");
            first.getTransaction().commit();
            stale.setCatalogStatus("INACTIVE");
            try {
                assertThatThrownBy(second::flush).isInstanceOf(jakarta.persistence.OptimisticLockException.class);
            } finally {
                if (second.getTransaction().isActive())
                    second.getTransaction().rollback();
            }
        }
        assertThat(jdbc.queryForObject("select row_version from ipd_packages where id=?", Long.class, id))
                .isEqualTo(1L);
        assertThat(jdbc.queryForObject("select catalog_status from ipd_packages where id=?", String.class, id))
                .isEqualTo("ACTIVE");
    }

    @Test
    void packagesEndpointReadsTheCurrentDefinitionFromThePostgresSchema() throws Exception {
        UUID department = UUID.randomUUID();
        UUID packageId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values(?,?,?,'General','GEN','ACTIVE',now(),now())",
                department, org, branch);
        jdbc.update(
                "insert into ipd_package_categories(id,organization_id,branch_id,code,name,status,created_by,created_at,updated_at) values(?,?,?,'IPC-READ','GENERAL_IPD','ACTIVE',?,now(),now())",
                categoryId, org, branch, user);
        jdbc.update(
                "insert into ipd_packages(id,organization_id,branch_id,code,catalog_status,created_by) values(?,?,?,'READ_TEST','ACTIVE',?)",
                packageId, org, branch, user);
        jdbc.update(
                "insert into ipd_package_versions(id,package_id,version_number,name,category,package_category_id,department_id,description,room_category,included_days,coverage_start_rule,created_by) values(?,?,1,'Standard Room Package','GENERAL_IPD',?,?,'Definition','GENERAL',1,'Legacy free text',?)",
                UUID.randomUUID(), packageId, categoryId, department, user);

        MockMvc api = MockMvcBuilders.standaloneSetup(
                new com.hms.modules.pricing.controller.IpdPricingController(pricing, analytics,
                        finance))
                .build();
        api.perform(get("/api/v1/owner/ipd-pricing/packages")
                .param("branchId", branch.toString())
                .param("search", "standard room"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("Standard Room Package"))
                .andExpect(jsonPath("$.data.items[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.items[0].pricing_status").value("PRICING_REQUIRED"));
    }

    @Test
    void resolvesCentralBranchAndExactScheduledBoundaryWithoutMutatingHistory() {
        Instant now = Instant.now();
        publish(row("IPD_BED", bed, null, "2400", now.minusSeconds(5), null), "INITIAL");
        var central = pricing.resolve(org, "IPD_BED", bed, branch, now);
        assertThat(central.amount()).isEqualByComparingTo("2400");
        publish(row("IPD_BED", bed, branch, "3000", now.minusSeconds(4), null), "INITIAL");
        var current = pricing.resolve(org, "IPD_BED", bed, branch, now);
        Instant future = now.plusSeconds(3600);
        publish(row("IPD_BED", bed, branch, "4000", future, current.versionId()), "REVISION");
        assertThat(pricing.resolve(org, "IPD_BED", bed, branch, future.minusNanos(1000)).amount())
                .isEqualByComparingTo("3000");
        assertThat(pricing.resolve(org, "IPD_BED", bed, branch, future).amount()).isEqualByComparingTo("4000");
        assertThatThrownBy(
                () -> jdbc.update("update service_price_versions set price=1 where id=?", central.versionId()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test
    void invalidBulkCreatesNothingAndStalePreviewCannotPublish() {
        var rejected = pricing.preview(new IpdPricingService.Batch("INITIAL",
                Arrays.asList(row("IPD_BED", bed, branch, "2400", Instant.now(), null), null)));
        assertThat(rejected.valid()).isFalse();
        assertThat(rejected.operationId()).isNull();
        var first = pricing.preview(new IpdPricingService.Batch("INITIAL",
                List.of(row("IPD_BED", bed, branch, "2400", Instant.now(), null))));
        var second = pricing.preview(new IpdPricingService.Batch("INITIAL",
                List.of(row("IPD_BED", bed, branch, "2500", Instant.now().plusSeconds(1), null))));
        pricing.publish(first.operationId());
        pricing.publish(first.operationId());
        assertThatThrownBy(() -> pricing.publish(second.operationId())).isInstanceOf(BusinessValidationException.class);
        assertThat(jdbc.queryForObject(
                "select count(*) from service_price_versions where organization_id=? and ipd_pricing", Integer.class,
                org)).isEqualTo(1);
    }

    @Test
    void enforcesOwnerHospitalAndBranchIsolation() {
        authenticate("HOSPITAL_ADMIN", org, branch);
        assertThatThrownBy(() -> pricing.preview(
                new IpdPricingService.Batch("INITIAL", List.of(row("IPD_BED", bed, branch, "1", Instant.now(), null)))))
                .isInstanceOf(AuthorizationException.class);
        authenticate("HOSPITAL_OWNER", UUID.randomUUID(), branch);
        assertThat(pricing.preview(
                new IpdPricingService.Batch("INITIAL", List.of(row("IPD_BED", bed, branch, "1", Instant.now(), null))))
                .valid()).isFalse();
        authenticate("HOSPITAL_OWNER", org, branch);
        assertThat(pricing.preview(new IpdPricingService.Batch("INITIAL",
                List.of(row("IPD_BED", bed, UUID.randomUUID(), "1", Instant.now(), null)))).valid()).isFalse();
    }

    @Test
    void unpricedInventoryStaysVisibleAndWardFallbackIsExplicit() {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) pricing
                .catalog("IPD_BED", branch, null, null, 0, 25).get("items");
        assertThat(items).hasSize(1);
        assertThat(items.getFirst().get("setup_status")).isEqualTo("SETUP_COMPLETED");
        assertThat(items.getFirst().get("pricing_readiness")).isEqualTo("PRICE_PENDING");
        assertThat(items.getFirst().get("applicable_price")).isNull();
        assertThat(items.getFirst().get("applicable_price_version_id")).isNull();
        assertThat(pricing.accommodation(org, branch, bed, Instant.now())).isNull();
        publish(row("IPD_WARD", ward, null, "1200", Instant.now().minusSeconds(1), null), "INITIAL");
        assertThat(pricing.accommodation(org, branch, bed, Instant.now()).amount()).isEqualByComparingTo("1200");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> readyItems = (List<Map<String, Object>>) pricing
                .catalog("IPD_BED", branch, null, null, 0, 25).get("items");
        assertThat(readyItems.getFirst().get("pricing_readiness")).isEqualTo("PRICE_READY");
        assertThat((BigDecimal) readyItems.getFirst().get("applicable_price"))
                .isEqualByComparingTo("1200");
        assertThat(readyItems.getFirst().get("applicable_price_version_id")).isNotNull();
        assertThat(readyItems.getFirst().get("applicable_price_kind")).isEqualTo("IPD_WARD");
    }

    @Test
    void categoryBedTariffAutomaticallyCoversFutureBedsInTheSameWardOnly() {
        String categoryKey = jdbc.queryForObject(
                "select bed_category_key from ipd_pricing_inventory where kind='IPD_BED' and service_id=?",
                String.class, bed);
        assertThat(categoryKey).isEqualTo(branch + ":" + ward + ":GENERAL:STANDARD");
        var categoryRule = new IpdPricingService.Row("IPD_BED", bed, branch,
                new BigDecimal("1250"), Instant.now().minusSeconds(1), "General bed category",
                null, null, true, categoryKey);
        publish(categoryRule, "INITIAL");

        UUID sameCategoryBed = UUID.randomUUID();
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,?,'B2','STANDARD','AVAILABLE',true,?,now(),now())
                """, sameCategoryBed, org, branch, ward, room, branch);
        var inherited = pricing.accommodation(org, branch, sameCategoryBed, Instant.now());
        assertThat(inherited).isNotNull();
        assertThat(inherited.amount()).isEqualByComparingTo("1250");
        UUID categoryVersionId = jdbc.queryForObject(
                "select id from service_price_versions where ipd_category_pricing and ipd_pricing_category_key=?",
                UUID.class, categoryKey);
        assertThat(inherited.versionId()).isEqualTo(categoryVersionId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> catalog = (List<Map<String, Object>>) pricing
                .catalog("IPD_BED", branch, null, null, 0, 25).get("items");
        assertThat(catalog).hasSize(2);
        assertThat(catalog).extracting(item -> item.get("service_id"))
                .containsExactlyInAnyOrder(bed, sameCategoryBed);
        assertThat(catalog).allSatisfy(item -> {
            assertThat(item.get("pricing_readiness")).isEqualTo("PRICE_READY");
            assertThat(item.get("applicable_price_version_id")).isEqualTo(categoryVersionId);
        });

        UUID otherWard = UUID.randomUUID();
        UUID otherWardBed = UUID.randomUUID();
        jdbc.update("""
                insert into wards(id,organization_id,branch_id,name,code,ward_type,status,facility_setup_id,created_at,updated_at)
                values(?,?,?,'Private','PVT','PRIVATE','ACTIVE',?,now(),now())
                """, otherWard, org, branch, branch);
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,'P1','STANDARD','AVAILABLE',true,?,now(),now())
                """, otherWardBed, org, branch, otherWard, branch);
        assertThat(pricing.accommodation(org, branch, otherWardBed, Instant.now())).isNull();
    }

    @Test
    void generalAndDeluxeStandardBedsUseSeparateCategoryTariffsAndFutureInheritance() {
        UUID deluxeRoom = UUID.randomUUID();
        UUID generalFutureBed = UUID.randomUUID();
        UUID deluxeBed = UUID.randomUUID();
        UUID deluxeFutureBed = UUID.randomUUID();
        jdbc.update("""
                insert into rooms(id,organization_id,branch_id,ward_id,room_number,room_name,room_type,status,capacity,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,?,'Deluxe','DELUXE','ACTIVE',1,?,now(),now())
                """, deluxeRoom, org, branch, ward, "D-101", branch);
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,?,'D1','STANDARD','AVAILABLE',true,?,now(),now())
                """, deluxeBed, org, branch, ward, deluxeRoom, branch);

        String generalKey = jdbc.queryForObject(
                "select bed_category_key from ipd_pricing_inventory where kind='IPD_BED' and service_id=?",
                String.class, bed);
        String deluxeKey = jdbc.queryForObject(
                "select bed_category_key from ipd_pricing_inventory where kind='IPD_BED' and service_id=?",
                String.class, deluxeBed);
        assertThat(generalKey).isEqualTo(branch + ":" + ward + ":GENERAL:STANDARD");
        assertThat(deluxeKey).isEqualTo(branch + ":" + ward + ":DELUXE:STANDARD");
        assertThat(generalKey).isNotEqualTo(deluxeKey);

        Instant effective = Instant.now().minusSeconds(1);
        publish(new IpdPricingService.Row("IPD_BED", bed, branch, new BigDecimal("300"),
                effective, "General STANDARD tariff", null, null, true, generalKey), "INITIAL");
        publish(new IpdPricingService.Row("IPD_BED", deluxeBed, branch, new BigDecimal("800"),
                effective, "Deluxe STANDARD tariff", null, null, true, deluxeKey), "INITIAL");

        assertThat(pricing.accommodation(org, branch, bed, Instant.now()).amount()).isEqualByComparingTo("300");
        assertThat(pricing.accommodation(org, branch, deluxeBed, Instant.now()).amount()).isEqualByComparingTo("800");

        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,?,'G2','STANDARD','AVAILABLE',true,?,now(),now())
                """, generalFutureBed, org, branch, ward, room, branch);
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,?,'D2','STANDARD','AVAILABLE',true,?,now(),now())
                """, deluxeFutureBed, org, branch, ward, deluxeRoom, branch);
        assertThat(pricing.accommodation(org, branch, generalFutureBed, Instant.now()).amount()).isEqualByComparingTo("300");
        assertThat(pricing.accommodation(org, branch, deluxeFutureBed, Instant.now()).amount()).isEqualByComparingTo("800");

        UUID generalVersion = jdbc.queryForObject(
                "select id from service_price_versions where ipd_pricing_category_key=?", UUID.class, generalKey);
        UUID deluxeVersion = jdbc.queryForObject(
                "select id from service_price_versions where ipd_pricing_category_key=?", UUID.class, deluxeKey);
        assertThat(generalVersion).isNotEqualTo(deluxeVersion);

        Instant revisionAt = Instant.now();
        publish(new IpdPricingService.Row("IPD_BED", generalFutureBed, branch, new BigDecimal("350"),
                revisionAt.plusSeconds(60), "General STANDARD revised tariff",
                generalVersion, null, true, generalKey), "REVISION");
        assertThat(pricing.accommodation(org, branch, generalFutureBed, revisionAt.plusSeconds(30)).amount())
                .isEqualByComparingTo("300");
        assertThat(pricing.accommodation(org, branch, generalFutureBed, revisionAt.plusSeconds(120)).amount())
                .isEqualByComparingTo("350");
        assertThat(pricing.accommodation(org, branch, deluxeFutureBed, revisionAt.plusSeconds(120).plusSeconds(1)).amount())
                .isEqualByComparingTo("800");
    }

    @Test
    void roomFallbackIsSelectedOnceAndNotDuplicatedPerOccupiedBed() {
        UUID roomBedTwo = UUID.randomUUID();
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?,?,?,?,?,'B2','STANDARD','AVAILABLE',true,?,now(),now())
                """, roomBedTwo, org, branch, ward, room, branch);
        publish(row("IPD_ROOM", room, branch, "450", Instant.now().minusSeconds(1), null), "INITIAL");

        assertThat(pricing.accommodation(org, branch, bed, Instant.now()).amount()).isEqualByComparingTo("450");
        assertThat(pricing.accommodation(org, branch, roomBedTwo, Instant.now()).amount()).isEqualByComparingTo("450");
        assertThat(pricing.resolve(org, "IPD_ROOM", room, branch, Instant.now()).amount()).isEqualByComparingTo("450");
    }

    @Test
    void canonicalAdmissionPostsFeeOnceAndLocksTariffAgainstLaterOwnerRevision() {
        Instant now = Instant.now();
        publish(row("IPD_ADMISSION", org, null, "500", now.minusSeconds(1), null), "INITIAL");
        publish(row("IPD_BED", bed, branch, "2400", now.minusSeconds(1), null), "INITIAL");
        var admitted = admissions.create(
                new com.hms.modules.ipd.dto.request.AdmissionRequest(
                        patient, null, "MEDICAL",
                        null, bed, "Clinical admission"));
        var assigned = jdbc.queryForMap("select * from bed_assignments where admission_id=?", admitted.id());
        assertThat(jdbc.queryForObject("select sum(gross_amount) from patient_charges where admission_id=?",
                BigDecimal.class, admitted.id())).isEqualByComparingTo("500");
        var version = pricing.resolve(org, "IPD_BED", bed, branch, Instant.now());
        publish(row("IPD_BED", bed, branch, "5000", Instant.now(), version.versionId()), "REVISION");
        assertThat(assigned.get("ipd_daily_tariff")).isEqualTo(new BigDecimal("2400.0000"));
        assertThat(jdbc.queryForObject("select ipd_daily_tariff from bed_assignments where admission_id=?",
                BigDecimal.class, admitted.id())).isEqualByComparingTo("2400");
        assertThatThrownBy(
                () -> jdbc.update("update bed_assignments set ipd_daily_tariff=1 where id=?", assigned.get("id")))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test
    void emergencyClinicalAdmissionContinuesWithoutAnInventedZeroPrice() {
        UUID type = UUID.randomUUID();
        jdbc.update(
                "insert into admission_types(id,organization_id,name,code,status) values(?,?,'Emergency','EMERGENCY','ACTIVE')",
                type, org);
        var admitted = admissions.create(
                new com.hms.modules.ipd.dto.request.AdmissionRequest(patient, null, "EMERGENCY", null, bed, "Emergency care"));
        assertThat(admitted.status()).isEqualTo("ADMITTED");
        assertThat(jdbc.queryForObject("select count(*) from ipd_financial_review_requests where admission_id=?",
                Integer.class, admitted.id())).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from patient_charges where admission_id=?", Integer.class,
                admitted.id())).isZero();
        assertThat(jdbc.queryForObject("select ipd_daily_tariff from bed_assignments where admission_id=?",
                BigDecimal.class, admitted.id())).isNull();
    }

    @Test
    void receptionistCannotAdmitToAnEmergencyBedUntilItsPriceIsReady() {
        UUID type = UUID.randomUUID();
        jdbc.update(
                "insert into admission_types(id,organization_id,name,code,status) values(?,?,'Emergency','EMERGENCY','ACTIVE')",
                type, org);
        authenticate("RECEPTIONIST", org, branch);
        assertThatThrownBy(() -> admissions.create(
                new com.hms.modules.ipd.dto.request.AdmissionRequest(patient, null, "EMERGENCY", null, bed, "Emergency care")))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("No effective published tariff exists");
        assertThat(jdbc.queryForObject("select count(*) from admissions where organization_id=?",
                Integer.class, org)).isZero();

        authenticate("HOSPITAL_OWNER", org, branch);
        publish(row("IPD_BED", bed, branch, "2400", Instant.now().minusSeconds(1), null), "INITIAL");
        authenticate("RECEPTIONIST", org, branch);
        var admitted = admissions.create(
                new com.hms.modules.ipd.dto.request.AdmissionRequest(patient, null, "EMERGENCY", null, bed, "Emergency care"));
        assertThat(jdbc.queryForObject("select ipd_daily_tariff from bed_assignments where admission_id=?",
                BigDecimal.class, admitted.id())).isEqualByComparingTo("2400");
    }

    void closedAdmission() {
        Instant now = Instant.now();
        publish(row("IPD_ADMISSION", org, null, "500", now.minusSeconds(15), null), "INITIAL");
        publish(row("IPD_BED", bed, branch, "2400", now.minusSeconds(15), null), "INITIAL");
        var fee = pricing.resolve(org, "IPD_ADMISSION", org, branch, now);
        var tariff = pricing.resolve(org, "IPD_BED", bed, branch, now);
        Instant start = now.minusSeconds(50 * 3600);
        jdbc.update(
                "insert into admissions(id,organization_id,branch_id,patient_id,admission_number,admitted_at,discharge_at,status) values(?,?,?,?,?,?,?,'DISCHARGED')",
                admission, org, branch, patient, admission.toString(), Timestamp.from(start), Timestamp.from(now));
        jdbc.update(
                "insert into ipd_admission_pricing(admission_id,organization_id,branch_id,tariff_version_id,amount,currency_code,locked_at) values(?,?,?,?,500,'INR',?)",
                admission, org, branch, fee.versionId(), Timestamp.from(start));
        jdbc.update(
                "insert into bed_assignments(id,admission_id,bed_id,assigned_at,released_at,status,ipd_tariff_version_id,ipd_daily_tariff,ipd_currency_code) values(?,?,?,?,?,'RELEASED',?,2400,'INR')",
                UUID.randomUUID(), admission, bed, Timestamp.from(start), Timestamp.from(now), tariff.versionId());
    }

    UUID issueAdmissionBill() {
        var admissionEntity = new com.hms.modules.ipd.entity.Admission();
        admissionEntity.setId(admission);
        admissionEntity.setPatientId(patient);
        return billing.postAdmission(admissionEntity,
                jdbc.queryForMap("select * from ipd_admission_pricing where admission_id=?", admission)).billId();
    }

    void runningAdmission() {
        Instant now = Instant.now();
        publish(row("IPD_ADMISSION", org, null, "500", now.minusSeconds(15), null), "INITIAL");
        publish(row("IPD_BED", bed, branch, "2400", now.minusSeconds(15), null), "INITIAL");
        var fee = pricing.resolve(org, "IPD_ADMISSION", org, branch, now);
        var tariff = pricing.resolve(org, "IPD_BED", bed, branch, now);
        Instant assignmentStart = now.minusSeconds(50 * 3600);
        jdbc.update(
                "insert into admissions(id,organization_id,branch_id,patient_id,admission_number,admitted_at,discharge_at,status) values(?,?,?,?,?,?,null,'ADMITTED')",
                admission, org, branch, patient, admission.toString(),
                Timestamp.from(assignmentStart.minusSeconds(3600)));
        jdbc.update(
                "insert into ipd_admission_pricing(admission_id,organization_id,branch_id,tariff_version_id,amount,currency_code,locked_at) values(?,?,?,?,500,'INR',?)",
                admission, org, branch, fee.versionId(), Timestamp.from(assignmentStart.minusSeconds(3600)));
        jdbc.update(
                "insert into bed_assignments(id,admission_id,bed_id,assigned_at,released_at,status,ipd_tariff_version_id,ipd_daily_tariff,ipd_currency_code) values(?,?,?,?,null,'ACTIVE',?,2400,'INR')",
                UUID.randomUUID(), admission, bed, Timestamp.from(assignmentStart), tariff.versionId());
    }

    @Test
    void postsAdmissionOnceAndHourlyOccupancyWithImmutableAmounts() {
        closedAdmission();
        var admissionEntity = new com.hms.modules.ipd.entity.Admission();
        admissionEntity.setId(admission);
        admissionEntity.setPatientId(patient);
        var admissionBilling = billing.postAdmission(admissionEntity,
                jdbc.queryForMap("select * from ipd_admission_pricing where admission_id=?", admission),
                new com.hms.modules.ipd.dto.request.AdmissionRequest(
                        patient, null, "ELECTIVE", null, null, "Observation"));
        assertThat(admissionBilling.billId()).isNotNull();

        var posted = billing.postCharges(admission);
        assertThat(posted).hasSize(4);
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_bills where id=? and status='ISSUED'",
                Integer.class, admissionBilling.billId())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_bill_items where patient_bill_id=?",
                Integer.class, admissionBilling.billId())).isEqualTo(4);
        assertThat(jdbc.queryForObject(
                "select grand_total from patient_bills where id=?",
                BigDecimal.class, admissionBilling.billId())).isEqualByComparingTo("5500");
        assertThat(jdbc.queryForObject(
                "select outstanding_amount from patient_bills where id=?",
                BigDecimal.class, admissionBilling.billId())).isEqualByComparingTo("5500");

        billing.postCharges(admission);
        assertThat(jdbc.queryForObject("select sum(gross_amount) from patient_charges where admission_id=?",
                BigDecimal.class, admission)).isEqualByComparingTo("5500");
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_bill_items where patient_bill_id=?",
                Integer.class, admissionBilling.billId())).isEqualTo(4);
        assertThat(billing.reconciliation(admission).get("discrepancies")).isEqualTo(List.of());
        var first = posted.getFirst();
        assertThatThrownBy(() -> jdbc.update("update patient_charges set gross_amount=1 where id=?",
                first.get("patient_charge_id"))).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(billing.preview(admission).get("ready")).isEqualTo(true);
        assertThat(billing.reconciliation(admission).get("settled")).isEqualTo(false);
        assertThatThrownBy(() -> billing.requireSettlement(admission)).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void finalPostingWithoutIssuedAdmissionBillRollsBackCharges() {
        closedAdmission();

        assertThatThrownBy(() -> billing.postCharges(admission))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("issued admission invoice");
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_charges where admission_id=?",
                Integer.class, admission)).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from ipd_charge_sources where admission_id=?",
                Integer.class, admission)).isZero();
    }

    @Test
    void runningPreviewUsesInitialBedAssignmentAndSeparatesEstimatedCharges() {
        runningAdmission();

        var preview = billing.preview(admission);

        assertThat(preview.get("ready")).isEqualTo(true);
        assertThat(preview.get("finalCalculation")).isEqualTo(false);
        assertThat((BigDecimal) preview.get("postedIpdCharges")).isZero();
        assertThat((BigDecimal) preview.get("estimatedUnpostedOccupancyCharges"))
                .isGreaterThan(new BigDecimal("5000"))
                .isLessThan(new BigDecimal("5010"));
        assertThat((BigDecimal) preview.get("estimatedIpdTotal"))
                .isEqualByComparingTo((BigDecimal) preview.get("estimatedUnpostedOccupancyCharges"));
        assertThat((BigDecimal) preview.get("successfullyAllocatedPayments")).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat((BigDecimal) preview.get("estimatedOutstanding"))
                .isEqualByComparingTo((BigDecimal) preview.get("estimatedIpdTotal"));
    }

    @Test
    void accruedOccupancyPostsOnceAndKeepsInvoiceBalanceAuthoritativeAfterPaymentsAndAdvance() {
        runningAdmission();
        var admissionEntity = new com.hms.modules.ipd.entity.Admission();
        admissionEntity.setId(admission);
        admissionEntity.setPatientId(patient);
        billing.postAdmission(admissionEntity, Map.of("amount", new BigDecimal("500")));

        authenticate("RECEPTIONIST", org, branch, Set.of("PATIENT_BILL_VIEW", "PATIENT_BILL_CREATE"));
        var first = billing.accrueCharges(admission);
        UUID billId = (UUID) first.get("billId");
        BigDecimal firstDue = (BigDecimal) first.get("balanceDue");
        assertThat((BigDecimal) first.get("newlyPostedOccupancyCharges"))
                .isEqualByComparingTo("4800");
        assertThat(firstDue).isEqualByComparingTo("5300");
        var issuedBill = (com.hms.modules.patientbilling.dto.response.PatientBillResponse) first.get("bill");
        assertThat(firstDue).isEqualByComparingTo(issuedBill.outstandingAmount());
        assertThat((BigDecimal) billing.preview(admission).get("estimatedUnpostedOccupancyCharges"))
                .isGreaterThan(BigDecimal.ZERO);

        UUID method = UUID.randomUUID();
        jdbc.update(
                "insert into payment_methods(id,organization_id,name,code,status) values(?,?,'Cash','CASH','ACTIVE')",
                method, org);
        authenticate("RECEPTIONIST", org, branch);
        UUID depositKey = UUID.randomUUID();
        finance.entry(admission, new IpdFinancialService.Entry(
                "DEPOSIT", new BigDecimal("500"), null, "Advance collected", "advance-receipt",
                depositKey, null));
        Map<String, Object> depositAudit = jdbc.queryForMap(
                "select actor_id,actor_name,actor_role from ipd_financial_entries where admission_id=? and idempotency_key=?",
                admission, depositKey);
        assertThat(depositAudit.get("actor_id")).isEqualTo(user);
        assertThat(depositAudit.get("actor_name")).isEqualTo("IPD Owner");
        assertThat(depositAudit.get("actor_role")).isEqualTo("RECEPTIONIST");
        assertThat(bills.get(billId).outstandingAmount()).isEqualTo(firstDue);
        finance.entry(admission, new IpdFinancialService.Entry(
                "DEPOSIT_APPLIED", new BigDecimal("250"), billId, "Advance allocated", null,
                UUID.randomUUID(), method));
        payments.create(billId, new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                method, new BigDecimal("1000"), "INR", "partial payment"));

        var repeated = billing.accrueCharges(admission);
        assertThat((BigDecimal) repeated.get("newlyPostedOccupancyCharges")).isZero();
        assertThat((BigDecimal) repeated.get("balanceDue"))
                .isEqualByComparingTo("4050");
        assertThat(jdbc.queryForObject(
                "select count(*) from ipd_charge_sources where admission_id=? and source_key like 'ACCOMMODATION_CYCLE:%:ACCRUAL:%'",
                Integer.class, admission)).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_bills where patient_id=? and status='ISSUED'",
                Integer.class, patient)).isEqualTo(1);
    }

    @Test
    void runningPreviewCountsSuccessfulPaymentsAllocatedToIpdBills() {
        closedAdmission();
        UUID issuedBillId = issueAdmissionBill();
        billing.postCharges(admission);
        UUID method = UUID.randomUUID();
        jdbc.update(
                "insert into payment_methods(id,organization_id,name,code,status) values(?,?,'Cash','CASH','ACTIVE')",
                method, org);
        authenticate("RECEPTIONIST", org, branch);
        payments.create(issuedBillId, new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(method,
                new BigDecimal("1000"), "INR", "partial payment"));

        var preview = billing.preview(admission);

        assertThat(preview.get("postedIpdCharges")).isEqualTo(new BigDecimal("5500.0000"));
        assertThat(preview.get("estimatedUnpostedOccupancyCharges")).isEqualTo(BigDecimal.ZERO.setScale(4));
        assertThat(preview.get("successfullyAllocatedPayments")).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(preview.get("estimatedOutstanding")).isEqualTo(new BigDecimal("4500.0000"));
    }

    @Test
    void depositsAreIdempotentAndNeverRevenueAndCannotBeOverRefunded() {
        closedAdmission();
        UUID key = UUID.randomUUID();
        Integer paymentCount = jdbc.queryForObject("select count(*) from patient_payments", Integer.class);
        var request = new IpdFinancialService.Entry("DEPOSIT", new BigDecimal("1000"), null, "Advance collected",
                "receipt-1", key, null);
        finance.entry(admission, request);
        finance.entry(admission, request);
        assertThat(finance.ledger(admission).get("unappliedDeposit")).isEqualTo(new BigDecimal("1000.0000"));
        assertThat(jdbc.queryForObject("select count(*) from patient_payments", Integer.class)).isEqualTo(paymentCount);
        assertThatThrownBy(
                () -> finance
                        .entry(admission,
                                new IpdFinancialService.Entry("DEPOSIT_REFUND", new BigDecimal("1001"), null, "Refund",
                                        "refund-1", UUID.randomUUID(), null)))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void claimsNeverAssumePendingCoverageApproved() {
        closedAdmission();
        assertThatThrownBy(() -> finance.payer(admission, new IpdFinancialService.Payer("CASHLESS", null,
                new BigDecimal("1000"), BigDecimal.ZERO, "PENDING", "Unapproved")))
                .isInstanceOf(BusinessValidationException.class);
        finance.payer(admission, new IpdFinancialService.Payer("TPA", "authorization-1", new BigDecimal("1000"),
                new BigDecimal("100"), "APPROVED", "Verified approval"));
        assertThat(finance.payers(admission)).hasSize(1);
        authenticate("RECEPTIONIST", org, branch);
        assertThatThrownBy(() -> finance.payer(admission, new IpdFinancialService.Payer("TPA", "x", BigDecimal.TEN,
                BigDecimal.ZERO, "APPROVED", "not authorized"))).isInstanceOf(AuthorizationException.class);
    }

    @Test
    void actualAnalyticsAndHistoryExecuteWithBranchScope() {
        closedAdmission();
        issueAdmissionBill();
        billing.postCharges(admission);
        assertThat(analytics.overview(branch, null, null)).containsKeys("admissions", "occupancy", "charges",
                "versions");
        assertThat((List<?>) analytics.reconciliation(branch, 0, 25).get("items")).hasSize(1);
        assertThat((List<?>) pricing.history(null, null, branch, false, 0, 25).get("items")).hasSize(2);
    }

    @Test
    void depositsPartialPaymentsNotesAndRefundsReconcileWithoutChangingIssuedTotals() {
        closedAdmission();
        billingIdentities.prepare(org, branch);
        var serviceIds = jdbc.queryForList("""
                select id from service_masters
                where organization_id=? and branch_id=? and code in ('IPD_ADMISSION','IPD_ACCOMMODATION')
                """, UUID.class, org, branch);
        assertThat(serviceIds).hasSize(2);
        for (UUID service : serviceIds) {
            jdbc.update(
                    "insert into ipd_tax_versions(id,organization_id,branch_id,service_id,rate,tax_code,verified_reference,effective_from,actor_id) values(?,?,?,?,0,'EXPLICIT_TEST_ZERO','Verified test-only historical rule',now()-interval '10 days',?)",
                    UUID.randomUUID(), org, branch, service, user);
        }
        UUID issuedBillId = issueAdmissionBill();
        billing.postCharges(admission);
        var chargeIds = jdbc.query("select id from patient_charges where admission_id=? order by id",
                (rs, n) -> rs.getObject(1, UUID.class), admission);
        var issued = bills.get(issuedBillId);
        assertThat(issued.grandTotal()).isEqualByComparingTo("5500");
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_tax_records where patient_bill_id=? and ipd_tax_version_id is not null",
                Integer.class, issued.id())).isEqualTo(chargeIds.size());
        UUID method = UUID.randomUUID();
        jdbc.update(
                "insert into payment_methods(id,organization_id,name,code,status) values(?,?,'Cash','CASH','ACTIVE')",
                method, org);
        UUID foreignMethod = UUID.randomUUID();
        jdbc.update(
                "insert into payment_methods(id,organization_id,name,code,status) values(?,?,'Foreign','FOREIGN','ACTIVE')",
                foreignMethod, UUID.randomUUID());
        List<?> paymentMethodItems = (List<?>) pricing.paymentMethods().get("items");
        assertThat(paymentMethodItems).extracting(item -> (Object) ((Map<?, ?>) item).get("id")).contains(method)
                .doesNotContain(foreignMethod);
        authenticate("RECEPTIONIST", org, branch);
        finance.entry(admission, new IpdFinancialService.Entry("DEPOSIT", new BigDecimal("1000"), null,
                "Advance received", "receipt", UUID.randomUUID(), null));
        UUID applyKey = UUID.randomUUID();
        var apply = new IpdFinancialService.Entry("DEPOSIT_APPLIED", new BigDecimal("1000"), issued.id(),
                "Apply advance", null, applyKey, method);
        finance.entry(admission, apply);
        finance.entry(admission, apply);
        assertThat(bills.get(issued.id()).outstandingAmount()).isEqualByComparingTo("4500");
        assertThatThrownBy(
                () -> payments.create(issued.id(),
                        new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(method,
                                new BigDecimal("4500"), "USD", "wrong currency")))
                .isInstanceOf(BusinessValidationException.class);
        authenticate("RECEPTIONIST", org, branch);
        var payment = payments.create(issued.id(), new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(
                method, new BigDecimal("4500"), "INR", "balance"));
        assertThat(billing.reconciliation(admission).get("settled")).isEqualTo(true);
        authenticate("HOSPITAL_OWNER", org, branch);
        finance.entry(admission, new IpdFinancialService.Entry("CREDIT_NOTE", new BigDecimal("100"), issued.id(),
                "Owner correction", null, UUID.randomUUID(), null));
        assertThat(bills.get(issued.id()).grandTotal()).isEqualByComparingTo("5500");
        var afterCreditNote = bills.get(issued.id());
        assertThat(afterCreditNote.outstandingAmount()).isEqualByComparingTo("0");
        assertThat(afterCreditNote.creditBalance()).isEqualByComparingTo("100");
        UUID refundMethod = UUID.randomUUID();
        jdbc.update(
                "insert into refund_methods(id,organization_id,name,code,status) values(?,?,'Cash','CASH','ACTIVE')",
                refundMethod, org);
        authenticate("RECEPTIONIST", org, branch);
        refunds.executeDirect(new com.hms.modules.patientbilling.dto.request.DirectPatientRefundRequest(
                payment.id(), refundMethod, new BigDecimal("100"), "Refund approved credit",
                "CASH", null, "IPD direct offline refund"));
        assertThat(billing.reconciliation(admission).get("settled")).isEqualTo(true);
        authenticate("HOSPITAL_OWNER", org, branch);
        finance.entry(admission, new IpdFinancialService.Entry("DEBIT_NOTE", new BigDecimal("200"), issued.id(),
                "Owner additional correction", null, UUID.randomUUID(), null));
        authenticate("RECEPTIONIST", org, branch);
        payments.create(issued.id(), new com.hms.modules.patientbilling.dto.request.PatientPaymentRequest(method,
                new BigDecimal("200"), "INR", "debit settlement"));
        assertThat(billing.reconciliation(admission).get("settled")).isEqualTo(true);
        assertThat(bills.get(issued.id()).grandTotal()).isEqualByComparingTo("5500");
    }

    @Test
    void receptionistCannotAuthorizeAnIpdDiscountAndNoClientTaxOverridesAreAccepted() {
        closedAdmission();
        issueAdmissionBill();
        billing.postCharges(admission);
        var ids = jdbc.query("select id from patient_charges where admission_id=?",
                (rs, n) -> rs.getObject(1, UUID.class), admission);
        var chargeEntities = patientCharges.findByIdIn(ids);
        authenticate("RECEPTIONIST", org, branch);
        var discountRequest = new com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest(
                patient, ids, null, admission, "FIXED", "Unapproved discount", null, BigDecimal.TEN, null);
        assertThatThrownBy(() -> billPolicy.validate(chargeEntities, discountRequest, BigDecimal.TEN))
                .isInstanceOf(AuthorizationException.class);
        authenticate("HOSPITAL_OWNER", org, branch);
        var taxOverrideRequest = new com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest(
                patient, ids, null, admission, null, null, null, null, BigDecimal.TEN);
        assertThatThrownBy(() -> billPolicy.validate(chargeEntities, taxOverrideRequest, BigDecimal.ZERO))
                .isInstanceOf(BusinessValidationException.class);
    }

    UUID packageId, definitionId, labId, labTariffId;

    void packageCatalog(boolean accommodation, boolean validate) {
        UUID department = UUID.randomUUID();
        packageId = UUID.randomUUID();
        definitionId = UUID.randomUUID();
        labId = UUID.randomUUID();
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values(?,?,?,'General','GEN','ACTIVE',now(),now())",
                department, org, branch);
        jdbc.update(
                "insert into lab_test_masters(id,organization_id,code,name,price,status,created_at,updated_at) values(?,?,'L1','Included test',100,'ACTIVE',now(),now())",
                labId, org);
        labTariffId = UUID.randomUUID();
        jdbc.update(
                "insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,currency_code,effective_from,status,created_by,version_number,operation_id,lab_pricing) values(?,?,?,'LAB_TEST',?,100,'INR',now()-interval '1 day','PUBLISHED',?,1,?,true)",
                labTariffId, org, branch, labId, user, UUID.randomUUID());
        jdbc.update(
                "insert into ipd_packages(id,organization_id,branch_id,code,catalog_status,created_by) values(?,?,?,'PKG','ACTIVE',?)",
                packageId, org, branch, user);
        UUID packageCategoryId = UUID.randomUUID();
        jdbc.update(
                "insert into ipd_package_categories(id,organization_id,branch_id,code,name,status,created_by,created_at,updated_at) values(?,?,?,'IPC-TEST','GENERAL_IPD','ACTIVE',?,now(),now())",
                packageCategoryId, org, branch, user);
        jdbc.update(
                "insert into ipd_package_versions(id,package_id,version_number,name,category,package_category_id,department_id,description,room_category,included_days,coverage_start_rule,created_by) values(?,?,1,'Package','GENERAL_IPD',?,?,'Definition','GENERAL',1,'Legacy free text',?)",
                definitionId, packageId, packageCategoryId, department, user);
        jdbc.update(
                "insert into ipd_package_version_services(id,package_version_id,service_type,service_id,service_name,quantity) values(?,?,'LAB',?,'Included test',1)",
                UUID.randomUUID(), definitionId, labId);
        var r = new IpdPricingService.Row("IPD_PACKAGE", packageId, branch, new BigDecimal("5000"),
                Instant.now().minusSeconds(1), "Approved package price", null, definitionId);
        publish(r, "INITIAL");
        if (accommodation)
            publish(row("IPD_WARD", ward, branch, "2400", Instant.now().minusSeconds(1), null), "INITIAL");
        if (validate)
            packages.coverage(new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Coverage(packageId,
                    definitionId, false, accommodation, accommodation ? "IPD_WARD" : null, accommodation ? ward : null,
                    true, "Owner verified structured coverage"));
        jdbc.update(
                "insert into admissions(id,organization_id,branch_id,patient_id,admission_number,admitted_at,status) values(?,?,?,?,?,now()-interval '1 hour','ADMITTED')",
                admission, org, branch, patient, admission.toString());
    }

    @Test
    void createsPackageDefinitionLinkedToActiveBranchCategory() {
        packageCatalog(false, false);
        UUID department = jdbc.queryForObject(
                "select id from departments where organization_id=? and branch_id=? and name='General'",
                UUID.class, org, branch);
        UUID categoryId = jdbc.queryForObject(
                "select id from ipd_package_categories where organization_id=? and branch_id=? and name='GENERAL_IPD'",
                UUID.class, org, branch);
        authenticate("HOSPITAL_ADMIN", org, branch);

        var created = packageCatalogService.create(new com.hms.modules.ipdpackage.dto.IpdPackageRequest(
                "New Package", null, "GENERAL_IPD", department, "Definition", null,
                null, null, null, List.of(), "DRAFT"));

        assertThat(created.packageCategoryId()).isEqualTo(categoryId);
        assertThat(created.roomCategory()).isNull();
        assertThat(created.includedDays()).isNull();
        assertThat(created.coverageStartRule()).isNull();
        assertThat(created.includedServices()).isEmpty();
        assertThat(jdbc.queryForObject(
                "select package_category_id from ipd_package_versions where id=?",
                UUID.class, jdbc.queryForObject(
                        "select id from ipd_package_versions where package_id=? and version_number=1",
                        UUID.class, created.id()))).isEqualTo(categoryId);
    }

    UUID clinical() {
        authenticate("DOCTOR", org, branch);
        UUID confirmation = (UUID) packages.clinical(admission, packageId, "Doctor confirms eligibility").get("id");
        authenticate("HOSPITAL_OWNER", org, branch);
        return confirmation;
    }

    void awaitDatabaseTimeAtOrAfter(Instant instant) {
        Instant deadline = Instant.now().plusSeconds(5);
        while (Instant.now().isBefore(deadline)) {
            Timestamp databaseNow = jdbc.queryForObject("select now()", Timestamp.class);
            if (!databaseNow.toInstant().isBefore(instant)) return;
            try {
                Thread.sleep(10);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Interrupted while awaiting the activation timestamp", interrupted);
            }
        }
        throw new AssertionError("Database clock did not reach the activation timestamp");
    }

    @Test
    void rejectsAmbiguousFreeTextAndRequiresStructuredCoverage() {
        packageCatalog(false, false);
        var preview = packages.preview(admission, packageId);
        assertThat(((List<?>) preview.get("postingBlockers")).contains("STRUCTURED_COVERAGE_VALIDATION_REQUIRED"))
                .isTrue();
        UUID confirmation = clinical();
        assertThatThrownBy(
                () -> packages.activate(admission,
                        new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId,
                                confirmation, "Authorized activation", UUID.randomUUID())))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void authorizedActivationLocksCoverageAtServerTimeAndRetriesOnce() {
        packageCatalog(true, true);
        UUID confirmation = clinical(), key = UUID.randomUUID();
        Instant before = Instant.now();
        var request = new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId,
                confirmation, "Approved activation", key);
        var first = packages.activate(admission, request);
        var again = packages.activate(admission, request);
        assertThat(again.get("id")).isEqualTo(first.get("id"));
        assertThat(((Timestamp) first.get("activated_at")).toInstant()).isAfterOrEqualTo(before.minusNanos(1000));
        assertThat(first.get("amount")).isEqualTo(new BigDecimal("5000.0000"));
        assertThat(jdbc.queryForObject("select count(*) from ipd_charge_sources where admission_id=?", Integer.class,
                admission)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("update ipd_package_activations set amount=1 where id=?", first.get("id")))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(
                () -> packages.activate(admission,
                        new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId,
                                confirmation, "Duplicate different key", UUID.randomUUID())))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void clinicalAndFinancialRolesStaySeparated() {
        packageCatalog(false, true);
        authenticate("RECEPTIONIST", org, branch);
        assertThatThrownBy(() -> packages.clinical(admission, packageId, "Not a doctor"))
                .isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(
                () -> packages.coverage(new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Coverage(
                        packageId, definitionId, false, false, null, null, false, "Not Owner")))
                .isInstanceOf(AuthorizationException.class);
    }

    UUID deliverySource(Instant performed) {
        UUID order = UUID.randomUUID(), item = UUID.randomUUID();
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,admission_id,status,ordered_at) values(?,?,?,?,?,'COMPLETED',now()-interval '30 minutes')",
                order, org, branch, patient, admission);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,status,price_snapshot) values(?,?,?,'COMPLETED',100)",
                item, order, labId);
        authenticate("DOCTOR", org, branch);
        packageServices.confirm(admission, new com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage.Delivery(
                "LAB", item, performed, "Clinical performance evidence"));
        authenticate("HOSPITAL_OWNER", org, branch);
        return item;
    }

    @Test
    void serviceBeforeActivationIsExcludedAndExactActivationBoundaryIsIncludedOnlyOnce() {
        packageCatalog(false, true);
        UUID confirmation = clinical();
        var activated = packages.activate(admission,
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId, confirmation,
                        "Activate", UUID.randomUUID()));
        Instant at = ((Timestamp) activated.get("activated_at")).toInstant();
        UUID before = deliverySource(at.minusSeconds(1));
        assertThat(packageServices.consume(admission, "LAB", before, labId, new BigDecimal("100"), labTariffId))
                .isFalse();
        UUID included = deliverySource(at);
        assertThat(packageServices.consume(admission, "LAB", included, labId, new BigDecimal("100"), labTariffId))
                .isTrue();
        assertThat(packageServices.consume(admission, "LAB", included, labId, new BigDecimal("100"), labTariffId))
                .isTrue();
        UUID extra = deliverySource(at);
        assertThat(packageServices.consume(admission, "LAB", extra, labId, new BigDecimal("100"), labTariffId))
                .isFalse();
        assertThat(jdbc.queryForObject("select count(*) from ipd_package_consumption where activation_id=?",
                Integer.class, activated.get("id"))).isEqualTo(1);
    }

    @Test
    void packageAccommodationSplitsAtActivationAndExpiryWithoutRestartingAdmissionClock() {
        packageCatalog(true, true);
        // Explicit structured validation accepts case differences in an existing
        // category label.
        jdbc.update("update ipd_package_versions set room_category='general' where id=?", definitionId);
        packages.coverage(new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Coverage(packageId,
                definitionId, false, true, "IPD_WARD", ward, false, "Same category; upgrades not authorized"));
        UUID confirmation = clinical();
        var activated = packages.activate(admission,
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId, confirmation,
                        "Activate", UUID.randomUUID()));
        Instant at = ((Timestamp) activated.get("activated_at")).toInstant(), start = at.minusSeconds(43200),
                end = at.plusSeconds(129600);
        UUID assignment = UUID.randomUUID(),
                version = pricing.resolve(org, "IPD_WARD", ward, branch, Instant.now()).versionId();
        jdbc.update(
                "insert into bed_assignments(id,admission_id,bed_id,assigned_at,released_at,status) values(?,?,?,?,?,'RELEASED')",
                assignment, admission, bed, Timestamp.from(start), Timestamp.from(end));
        var original = List.of(
                new IpdAccommodationCalculator.Segment(assignment, version, start, end, new BigDecimal("2400"), "INR"));
        var covered = packageAccommodation.apply(admission, original);
        assertThat(covered).hasSize(3);
        var calculated = IpdAccommodationCalculator.calculate(start, end, covered);
        assertThat(calculated.cycles()).hasSize(2);
        assertThat(calculated.total()).isEqualByComparingTo("2400");
        assertThat(original.getFirst().dailyTariff()).isEqualByComparingTo("2400");
    }

    @Test
    void packageUpgradeUsesLockedPositiveDifferentialAndNoDowngradeRefund() {
        packageCatalog(true, true);
        UUID confirmation = clinical();
        var activated = packages.activate(admission,
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId, confirmation,
                        "Activate", UUID.randomUUID()));
        Instant at = ((Timestamp) activated.get("activated_at")).toInstant();
        UUID upgradedWard = UUID.randomUUID(), upgradedBed = UUID.randomUUID(), assignment = UUID.randomUUID();
        jdbc.update(
                "insert into wards(id,organization_id,branch_id,name,code,ward_type,status) values(?,?,?,'ICU','ICU','ICU','ACTIVE')",
                upgradedWard, org, branch);
        jdbc.update(
                "insert into beds(id,organization_id,branch_id,ward_id,bed_number,bed_type,status,active) values(?,?,?,?,'ICU1','ICU','AVAILABLE',true)",
                upgradedBed, org, branch, upgradedWard);
        jdbc.update(
                "insert into bed_assignments(id,admission_id,bed_id,assigned_at,released_at,status) values(?,?,?,?,?,'RELEASED')",
                assignment, admission, upgradedBed, Timestamp.from(at), Timestamp.from(at.plusSeconds(86400)));
        UUID version = (UUID) activated.get("accommodation_tariff_version_id");
        var upgrade = packageAccommodation.apply(admission, List.of(new IpdAccommodationCalculator.Segment(assignment,
                version, at, at.plusSeconds(86400), new BigDecimal("4800"), "INR")));
        assertThat(upgrade.getFirst().dailyTariff()).isEqualByComparingTo("2400");
        var downgrade = packageAccommodation.apply(admission, List.of(new IpdAccommodationCalculator.Segment(assignment,
                version, at, at.plusSeconds(86400), new BigDecimal("1200"), "INR")));
        assertThat(downgrade.getFirst().dailyTariff()).isZero();
        jdbc.update("update wards set ward_type=null where id=?", upgradedWard);
        assertThatThrownBy(
                () -> packageAccommodation
                        .apply(admission,
                                List.of(new IpdAccommodationCalculator.Segment(assignment, version, at,
                                        at.plusSeconds(86400), new BigDecimal("4800"), "INR"))))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void concurrentPublicationRejectsOneStalePreview() throws Exception {
        var first = pricing.preview(new IpdPricingService.Batch("INITIAL",
                List.of(row("IPD_BED", bed, branch, "2400", Instant.now(), null))));
        var second = pricing.preview(new IpdPricingService.Batch("INITIAL",
                List.of(row("IPD_BED", bed, branch, "2500", Instant.now().plusSeconds(1), null))));
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var futures = executor.invokeAll(
                    List.of((java.util.concurrent.Callable<Boolean>) () -> concurrentPublish(first.operationId()),
                            () -> concurrentPublish(second.operationId())));
            assertThat(futures.stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }).filter(result -> Boolean.TRUE.equals(result)).count()).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject(
                "select count(*) from service_price_versions where organization_id=? and ipd_pricing", Integer.class,
                org)).isEqualTo(1);
    }

    boolean concurrentPublish(UUID operation) {
        authenticate("HOSPITAL_OWNER", org, branch);
        try {
            pricing.publish(operation);
            return true;
        } catch (BusinessValidationException stale) {
            return false;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    UUID packageInvoice() {
        var ids = jdbc.query("select id from patient_charges where admission_id=?",
                (rs, n) -> rs.getObject(1, UUID.class), admission);
        UUID service = jdbc.queryForObject("select service_id from patient_charges where id=?", UUID.class,
                ids.getFirst());
        finance.tax(new IpdFinancialService.Tax(service, branch, BigDecimal.ZERO, "EXPLICIT_TEST_ZERO",
                "Verified test-only zero rate", Instant.now().minusSeconds(10)));
        var bill = bills.create(new com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest(patient, ids,
                null, admission, null, null, null, null, null));
        bills.issue(bill.id());
        return bill.id();
    }

    @Test
    void cancellationBeforeServiceDeliveryAppendsCreditWithoutRewritingInvoiceOrRefunding() {
        packageCatalog(false, true);
        UUID firstClinical = clinical();
        var activation = packages.activate(admission,
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId, firstClinical,
                        "Activate", UUID.randomUUID()));
        UUID bill = packageInvoice();
        assertThatThrownBy(() -> packages.requestAdjustment(admission, (UUID) activation.get("id"),
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Adjustment("CANCELLATION", null,
                        firstClinical, "Stale confirmation")))
                .isInstanceOf(BusinessValidationException.class);
        awaitDatabaseTimeAtOrAfter(((Timestamp) activation.get("activated_at")).toInstant());
        UUID changedClinical = clinical();
        var request = packages.requestAdjustment(admission, (UUID) activation.get("id"),
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Adjustment("CANCELLATION", null,
                        changedClinical, "Eligibility changed before delivery"));
        UUID requestId = (UUID) request.get("id");
        assertThat(packages.adjustmentPreview(admission, requestId).get("adjustmentExact")).isEqualTo("-5000.0000");
        packages.approve(admission, requestId, new BigDecimal("-5000"), "Owner approved reconciled cancellation");
        packages.approve(admission, requestId, new BigDecimal("-5000"), "Idempotent approval retry");
        assertThat(bills.get(bill).grandTotal()).isEqualByComparingTo("5000");
        assertThat(bills.get(bill).outstandingAmount()).isZero();
        assertThat(jdbc.queryForObject(
                "select count(*) from ipd_financial_entries where admission_id=? and entry_type='CREDIT_NOTE'",
                Integer.class, admission)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from patient_refunds r join patient_payments p on p.id=r.patient_payment_id where p.patient_bill_id=?",
                Integer.class, bill)).isZero();
        assertThatThrownBy(() -> packages.reject(admission, requestId, "Cannot reject approved request"))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void cancellationAfterDeliveryUsesHistoricalConsumedTariffAndRejectsChangedPreview() {
        packageCatalog(false, true);
        UUID confirmation = clinical();
        var activation = packages.activate(admission,
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId, confirmation,
                        "Activate", UUID.randomUUID()));
        UUID source = deliverySource(((Timestamp) activation.get("activated_at")).toInstant());
        packageServices.consume(admission, "LAB", source, labId, new BigDecimal("100"), labTariffId);
        UUID bill = packageInvoice();
        UUID changedClinical = clinical();
        var request = packages.requestAdjustment(admission, (UUID) activation.get("id"),
                new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Adjustment("CANCELLATION", null,
                        changedClinical, "Delivered test retained"));
        UUID requestId = (UUID) request.get("id");
        assertThat(packages.adjustmentPreview(admission, requestId).get("adjustmentExact")).isEqualTo("-4900.0000");
        assertThatThrownBy(() -> packages.approve(admission, requestId, new BigDecimal("-5000"), "Stale amount"))
                .isInstanceOf(BusinessValidationException.class);
        packages.approve(admission, requestId, new BigDecimal("-4900"), "Owner approved historical test charge");
        assertThat(bills.get(bill).grandTotal()).isEqualByComparingTo("5000");
        assertThat(bills.get(bill).outstandingAmount()).isEqualByComparingTo("100");
    }

    @Test
    void concurrentActivationRetryCreatesOneSnapshotAndOneCharge() throws Exception {
        packageCatalog(false, true);
        UUID confirmation = clinical();
        var request = new com.hms.modules.ipdpackage.service.IpdPackageActivationService.Activation(packageId,
                confirmation, "Activate once", UUID.randomUUID());
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<UUID> action = () -> {
                authenticate("HOSPITAL_OWNER", org, branch);
                try {
                    return (UUID) packages.activate(admission, request).get("id");
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            var result = executor.invokeAll(List.of(action, action));
            assertThat(result.get(0).get()).isEqualTo(result.get(1).get());
        }
        assertThat(jdbc.queryForObject("select count(*) from ipd_package_activations where admission_id=?",
                Integer.class, admission)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from ipd_charge_sources where admission_id=?", Integer.class,
                admission)).isEqualTo(1);
    }

    @Test
    void durablePricingNotificationsAreScopedAndDeduplicated() {
        UUID role = UUID.randomUUID();
        jdbc.update(
                "insert into roles(id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) values(?,?,'HOSPITAL_OWNER','Owner','ORGANIZATION',false,'ACTIVE',now(),now())",
                role, org);
        jdbc.update(
                "insert into user_roles(id,user_id,role_id,organization_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, role, org, user);
        publish(row("IPD_BED", bed, branch, "2400", Instant.now().minusSeconds(1), null), "INITIAL");
        notifications.reconcile();
        Integer first = jdbc.queryForObject(
                "select count(*) from notifications where organization_id=? and user_id=? and event_type='IPD_PRICING_CHANGED'",
                Integer.class, org, user);
        assertThat(first).isPositive();
        notifications.reconcile();
        assertThat(jdbc.queryForObject(
                "select count(*) from notifications where organization_id=? and user_id=? and event_type='IPD_PRICING_CHANGED'",
                Integer.class, org, user)).isEqualTo(first);
        assertThat(jdbc.queryForObject("select count(*) from notifications where organization_id<>? and user_id=?",
                Integer.class, org, user)).isZero();
    }

    @Test
    void receptionistReadsEffectivePricesOnlyInTheAuthenticatedBranch() {
        publish(row("IPD_ADMISSION", org, null, "500", Instant.now().minusSeconds(1), null), "INITIAL");
        publish(row("IPD_BED", bed, branch, "2400", Instant.now().minusSeconds(1), null), "INITIAL");
        authenticate("RECEPTIONIST", org, branch);
        var response = (com.hms.common.response.ApiResponse<?>) effectivePrices.admission();
        var available = (com.hms.modules.ipd.controller.IpdEffectivePricingController.Availability) response.data();
        assertThat(available.status()).isEqualTo("CONFIGURED");
        assertThat(available.price().amount()).isEqualByComparingTo("500");
        var bedResponse = (com.hms.common.response.ApiResponse<?>) effectivePrices.bed(bed);
        var bedAvailability = (com.hms.modules.ipd.controller.IpdEffectivePricingController.Availability) bedResponse.data();
        assertThat(bedAvailability.status()).isEqualTo("PRICE_READY");
        assertThat(bedAvailability.price().amount()).isEqualByComparingTo("2400");
        authenticate("RECEPTIONIST", org, UUID.randomUUID());
        assertThatThrownBy(() -> effectivePrices.bed(bed)).isInstanceOf(AuthorizationException.class);
    }
}
