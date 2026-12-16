package com.hms.modules.pricing.service;

import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.notification.service.NotificationService;
import com.hms.modules.radiology.service.RadiologyBillingService;
import com.hms.security.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Pricing behavior against the complete migration chain on disposable
 * PostgreSQL.
 */
class RadiologyPricingPostgresTest {
    static JdbcTemplate jdbc;
    static TransactionTemplate tx;
    RadiologyPricing prices;
    RadiologyBillingService billing;
    AuditService audit;
    UUID org, branch, user, procedure, patient;

    @BeforeAll
    static void schema() {
        String url = System.getProperty("hms.test.jdbc-url");
        Assumptions.assumeTrue(url != null, "Run with Test-Postgres.ps1 against its disposable database");
        if (url == null)
            return;
        if (!url.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):[0-9]+/hms_test(_[A-Za-z0-9]+)*(\\?.*)?"))
            throw new IllegalArgumentException("Disposable loopback database required");
        String schema = "radiology_" + UUID.randomUUID().toString().replace("-", "");
        var ds = new DriverManagerDataSource(url + "?currentSchema=" + schema,
                System.getProperty("hms.test.jdbc-user", "hms_test"),
                System.getProperty("hms.test.jdbc-password", ""));
        Flyway.configure().dataSource(ds).schemas(schema).defaultSchema(schema).load().migrate();
        jdbc = new JdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    @BeforeEach
    void fixture() {
        org = UUID.randomUUID();
        branch = UUID.randomUUID();
        user = UUID.randomUUID();
        procedure = UUID.randomUUID();
        patient = UUID.randomUUID();
        jdbc.update(
                "insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values(?, 'Hospital', ?, ?, ?,'Asia/Kolkata','INR','ACTIVE',now(),now())",
                org, org.toString(), org.toString().replace("-", ""), org + "@test.invalid");
        jdbc.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Branch',?,'Asia/Kolkata','ACTIVE',now(),now())",
                branch, org, branch.toString());
        jdbc.update(
                "insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Owner','Imaging',?,'ACTIVE','ACTIVE',now(),now())",
                user, org, user + "@test.invalid");
        jdbc.update(
                "insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,?,'Patient','Imaging','ACTIVE',now(),now())",
                patient, org, branch, patient.toString());
        jdbc.update(
                "insert into radiology_procedures(id,organization_id,name,code,status) values(?,?,'Chest X-Ray',?,'ACTIVE')",
                procedure, org, procedure.toString());
        audit = mock(AuditService.class);
        var auth = new AuthorizationService();
        prices = new RadiologyPricing(jdbc, auth, audit);
        billing = createBillingService(auth);
        login("HOSPITAL_OWNER", org, branch);
    }

    RadiologyBillingService createBillingService(AuthorizationService auth) {
        var constructors = Arrays.stream(RadiologyBillingService.class.getDeclaredConstructors())
                .filter(c -> Arrays.asList(c.getParameterTypes()).contains(JdbcTemplate.class)
                        && Arrays.asList(c.getParameterTypes()).contains(RadiologyPricing.class))
                .sorted(Comparator.comparingInt(
                    (java.lang.reflect.Constructor<?> constructor) -> constructor.getParameterCount())).toList();
        for (var constructor : constructors) {
            try {
                Object[] args = Arrays.stream(constructor.getParameterTypes()).map(type -> {
                    if (type == JdbcTemplate.class)
                        return jdbc;
                    if (type == AuthorizationService.class)
                        return auth;
                    if (type == RadiologyPricing.class)
                        return prices;
                    if (type == AuditService.class)
                        return audit;
                    if (type == boolean.class)
                        return false;
                    if (type == int.class)
                        return 0;
                    if (type == long.class)
                        return 0L;
                    if (type == double.class)
                        return 0D;
                    if (type == float.class)
                        return 0F;
                    if (type == short.class)
                        return (short) 0;
                    if (type == byte.class)
                        return (byte) 0;
                    if (type == char.class)
                        return '\0';
                    return mock(type);
                }).toArray();
                constructor.setAccessible(true);
                return (RadiologyBillingService) constructor.newInstance(args);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Could not construct RadiologyBillingService for PostgreSQL test", ex);
            }
        }
        throw new IllegalStateException("No compatible RadiologyBillingService constructor found");
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    void login(String role, UUID hospital, UUID scope) {
        var principal = new AuthenticatedUser(user, hospital, scope, Set.of(role), Set.of("PATIENT_CHARGE_CREATE"), 0);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    <T> T transaction(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }

    RadiologyPricing.Row row(UUID scope, String amount, Instant at, UUID base) {
        return new RadiologyPricing.Row(procedure, scope, new BigDecimal(amount), at, "Approved imaging prices", base);
    }

    RadiologyPricing.Preview preview(String mode, String adjustment, RadiologyPricing.Row... rows) {
        return transaction(() -> prices.preview(new RadiologyPricing.Batch(mode, adjustment, List.of(rows))));
    }

    UUID publish(String mode, RadiologyPricing.Row row) {
        var p = preview(mode, "EXACT", row);
        assertThat(p.valid()).as(p.rows().toString()).isTrue();
        transaction(() -> prices.publish(p.operationId()));
        return p.operationId();
    }

    @Test
    void resolvesFutureOverrideAndCentralRevisionWithoutMutatingHistory() {
        Instant now = Instant.now();
        publish("INITIAL", row(null, "1000", now.minusSeconds(5), null));
        var central = prices.resolve(org, procedure, branch, now);
        assertThat(central.price()).isEqualByComparingTo("1000");
        publish("INITIAL", row(branch, "1500", now.plusSeconds(3600), null));
        assertThat(prices.resolve(org, procedure, branch, now).price()).isEqualByComparingTo("1000");
        publish("REVISION", row(null, "1200", now, central.versionId()));
        assertThat(prices.resolve(org, procedure, branch, now.plusSeconds(1)).price()).isEqualByComparingTo("1200");
        assertThat(prices.resolve(org, procedure, branch, now.plusSeconds(3601)).price()).isEqualByComparingTo("1500");
        assertThatThrownBy(
                () -> jdbc.update("update service_price_versions set price=1 where id=?", central.versionId()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("delete from service_price_versions where id=?", central.versionId()))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(prices.catalog(branch, null).getFirst().get("current_price")).isEqualTo(new BigDecimal("1200.0000"));
    }

    @Test
    void rejectsStalePreviewAndRetriesPublishedOperation() {
        Instant now = Instant.now();
        var first = preview("INITIAL", "EXACT", row(null, "500", now, null));
        var stale = preview("INITIAL", "EXACT", row(null, "600", now.plusSeconds(1), null));
        transaction(() -> prices.publish(first.operationId()));
        transaction(() -> prices.publish(first.operationId()));
        assertThatThrownBy(() -> transaction(() -> prices.publish(stale.operationId())))
                .isInstanceOf(BusinessValidationException.class);
        assertThat(jdbc.queryForObject("select count(*) from service_price_versions where organization_id=?",
                Integer.class, org)).isEqualTo(1);
    }

    @Test
    void validatesBulkAtomicallyAndDetectsDuplicateRows() {
        var rejected = preview("INITIAL", "EXACT", row(null, "500", Instant.now(), null),
                row(null, "600", Instant.now(), null));
        assertThat(rejected.valid()).isFalse();
        assertThat(rejected.operationId()).isNull();
        assertThat(prices.resolve(org, procedure, branch, Instant.now())).isNull();
        var valid = preview("INITIAL", "EXACT", row(null, "500", Instant.now(), null),
                row(branch, "600", Instant.now(), null));
        transaction(() -> prices.publish(valid.operationId()));
        assertThat(prices.history(procedure, null)).hasSize(1);
        assertThat(prices.history(procedure, branch)).hasSize(1);
    }

    @Test
    void ownerAndTenantAndBranchIsolation() {
        for (String role : List.of("HOSPITAL_ADMIN", "RECEPTIONIST", "RADIOLOGY_STAFF", "DOCTOR")) {
            login(role, org, branch);
            assertThatThrownBy(() -> preview("INITIAL", "EXACT", row(null, "500", Instant.now(), null)))
                    .isInstanceOf(AuthorizationException.class);
        }
        login("HOSPITAL_OWNER", UUID.randomUUID(), branch);
        assertThatThrownBy(() -> prices.resolve(org, procedure, branch, Instant.now()))
                .isInstanceOf(AuthorizationException.class);
        login("HOSPITAL_OWNER", org, branch);
        assertThat(preview("INITIAL", "EXACT", row(UUID.randomUUID(), "500", Instant.now(), null)).valid()).isFalse();
    }

    @Test
    void snapshotIsIdempotentAndUnaffectedByRevisions() {
        UUID order = UUID.randomUUID();
        jdbc.update(
                "insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,status,ordered_at) values(?,?,?,?,?,'ORDERED',now())",
                order, org, branch, patient, procedure);
        login("RECEPTIONIST", org, branch);
        assertThatThrownBy(() -> billing.preview(order)).isInstanceOf(BusinessValidationException.class);
        login("HOSPITAL_OWNER", org, branch);
        publish("INITIAL", row(null, "1000", Instant.now().minusSeconds(5), null));
        var current = prices.resolve(org, procedure, branch, Instant.now());
        login("RECEPTIONIST", org, branch);
        var charge = transaction(() -> billing.charge(order));
        assertThat(transaction(() -> billing.charge(order)).get("id")).isEqualTo(charge.get("id"));
        login("HOSPITAL_OWNER", org, branch);
        publish("REVISION", row(null, "1500", Instant.now(), current.versionId()));
        assertThat(jdbc.queryForObject("select unit_price from patient_charges where id=?", BigDecimal.class,
                charge.get("id"))).isEqualByComparingTo("1000");
        assertThatThrownBy(() -> jdbc.update("update patient_charges set unit_price=1 where id=?", charge.get("id")))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        login("RECEPTIONIST", org, UUID.randomUUID());
        assertThatThrownBy(() -> billing.preview(order)).isInstanceOf(AuthorizationException.class);
    }

    @Test
    void competingPublicationHasExactlyOneWinner() throws Exception {
        var one = preview("INITIAL", "EXACT", row(null, "500", Instant.now(), null));
        var two = preview("INITIAL", "EXACT", row(null, "600", Instant.now(), null));
        try (var executor = Executors.newFixedThreadPool(2)) {
            var futures = List.of(one, two).stream().map(p -> executor.submit(() -> {
                login("HOSPITAL_OWNER", org, branch);
                try {
                    transaction(() -> prices.publish(p.operationId()));
                    return true;
                } catch (BusinessValidationException ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            })).toList();
            int count = 0;
            for (var future : futures)
                if (future.get(30, TimeUnit.SECONDS))
                    count++;
            assertThat(count).isEqualTo(1);
        }
    }

    @Test
    void notificationScannerDeduplicatesAndSuppressesCentralAlertsUnderOverride() {
        Instant now = Instant.now();
        publish("INITIAL", row(branch, "600", now.minusSeconds(10), null));
        publish("INITIAL", row(null, "500", now.minusSeconds(5), null));
        var notifications = mock(NotificationService.class);
        var scanner = new RadiologyPricingNotifications(jdbc, notifications);
        transaction(() -> {
            scanner.reconcile();
            return null;
        });
        transaction(() -> {
            scanner.reconcile();
            return null;
        });
        assertThat(jdbc.queryForObject(
                "select count(*) from radiology_pricing_events where event_key like 'publication:%' and event_key like ?",
                Integer.class, "%:" + branch)).isEqualTo(1);
    }

    @Test
    void importsRequireValidationAndRejectUnsafeFiles() throws Exception {
        var imports = new RadiologyPricingImport(prices, new AuthorizationService());
        String csv = imports.template() + procedure + ",CENTRAL,,500," + Instant.now() + ",Approved,,EXACT\r\n";
        var file = new org.springframework.mock.web.MockMultipartFile("file", "prices.csv", "text/csv",
                csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var valid = transaction(() -> {
            try {
                return imports.validate(file, "INITIAL");
            } catch (java.io.IOException ex) {
                throw new RuntimeException(ex);
            }
        });
        assertThat(valid.valid()).isTrue();
        assertThat(prices.resolve(org, procedure, branch, Instant.now())).isNull();
        var xlsx = DoctorFeeWorkbookReader.write(DoctorFeeImport.parse(csv));
        assertThat(imports.validate(new org.springframework.mock.web.MockMultipartFile("file", "prices.xlsx",
                "application/octet-stream", xlsx), "INITIAL").valid()).isTrue();
        transaction(() -> prices.publish(valid.operationId()));
        assertThat(prices.resolve(org, procedure, branch, Instant.now()).price()).isEqualByComparingTo("500");
        var bad = new org.springframework.mock.web.MockMultipartFile("file", "prices.csv", "text/csv",
                (imports.template() + "=formula,CENTRAL,,500," + Instant.now() + ",Approved,,EXACT\r\n")
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThat(imports.validate(bad, "INITIAL").valid()).isFalse();
        var tooLarge = new org.springframework.mock.web.MockMultipartFile("file", "prices.csv", "text/csv",
                new byte[2_000_001]);
        assertThatThrownBy(() -> imports.validate(tooLarge, "INITIAL")).isInstanceOf(BusinessValidationException.class);
        assertThat(imports.validate(new org.springframework.mock.web.MockMultipartFile("file", "prices.xlsx",
                "application/octet-stream", xlsx), "INITIAL").valid()).isFalse();
    }

    @Test
    void revisionAndExactOverrideAreCalculatedFromAuthoritativeScope() {
        publish("INITIAL", row(null, "1000", Instant.now().minusSeconds(5), null));
        var base = prices.resolve(org, procedure, branch, Instant.now());
        var percent = preview("REVISION", "PERCENT_INCREASE", row(null, "12.5", Instant.now(), base.versionId()));
        assertThat(percent.rows().getFirst().proposedPrice()).isEqualByComparingTo("1125");
        var exact = preview("REVISION", "PERCENT_INCREASE", new RadiologyPricing.Row(procedure, null,
                new BigDecimal("12.5"), Instant.now(), "Approved override", base.versionId(), new BigDecimal("1100")));
        assertThat(exact.rows().getFirst().proposedPrice()).isEqualByComparingTo("1100");
        transaction(() -> prices.publish(exact.operationId()));
        assertThatThrownBy(() -> transaction(() -> prices.publish(percent.operationId())))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void modalityFilterUsesCatalogMappingForOrdersAndPricingCounts() {
        UUID modality = UUID.randomUUID();
        jdbc.update(
                "insert into radiology_modalities(id,organization_id,name,code,status) values(?,?,'X-Ray',?,'ACTIVE')",
                modality, org, modality.toString());
        jdbc.update("update radiology_procedures set modality_id=? where id=?", modality, procedure);
        jdbc.update(
                "insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,status,ordered_at) values(?,?,?,?,?,'ORDERED',now())",
                UUID.randomUUID(), org, branch, patient, procedure);
        var analytics = new RadiologyPricingAnalytics(jdbc, new AuthorizationService(), prices);
        assertThat(prices.catalog(branch, null).getFirst()).containsEntry("modality_id", modality)
                .containsEntry("modality", "X-Ray");
        var matching = analytics.read(branch, null, modality, null, null);
        assertThat(matching.get("totalServices")).isEqualTo(1);
        assertThat((List<?>) matching.get("services")).hasSize(1);
        var other = analytics.read(branch, null, UUID.randomUUID(), null, null);
        assertThat(other.get("totalServices")).isEqualTo(0);
        assertThat((List<?>) other.get("services")).isEmpty();
    }
}
