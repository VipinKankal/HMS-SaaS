package com.hms.modules.ipd;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.BedService;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.security.AuthenticatedUser;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "logging.level.root=WARN"
})
@EnabledIf("databaseAvailable")
class BedTransferPostgresIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private IpdPricingService pricing;

    @Autowired
    private BedAssignmentService transfers;

    @Autowired
    private BedService beds;

    private UUID organizationId;
    private UUID branchId;
    private UUID userId;
    private UUID wardId;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        userId = UUID.randomUUID();
        wardId = UUID.randomUUID();
        jdbc.update("""
                insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at)
                values(?, 'Transfer Test Hospital', ?, ?, ?, 'Asia/Kolkata', 'INR', 'ACTIVE', now(), now())
                """, organizationId, organizationId.toString(),
                organizationId.toString().replace("-", ""), organizationId + "@transfer.invalid");
        jdbc.update("""
                insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at)
                values(?, ?, 'Transfer Test Branch', ?, 'Asia/Kolkata', 'ACTIVE', now(), now())
                """, branchId, organizationId, branchId.toString());
        jdbc.update("""
                insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at)
                values(?, ?, 'Transfer', 'Tester', ?, 'ACTIVE', 'ACTIVE', now(), now())
                """, userId, organizationId, userId + "@transfer.invalid");
        jdbc.update("""
                insert into facility_setup_batches(id,branch_id,setup_status,created_by,completed_at,completed_by)
                values(?, ?, 'SETUP_COMPLETED', ?, now(), ?)
                """, branchId, branchId, userId, userId);
        jdbc.update("""
                insert into wards(id,organization_id,branch_id,name,code,ward_type,status,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, 'Transfer Ward', ?, 'GENERAL', 'ACTIVE', ?, now(), now())
                """, wardId, organizationId, branchId, wardId.toString(), branchId);
        authenticate("HOSPITAL_OWNER", Set.of());
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RECEPTIONIST", "HOSPITAL_ADMIN"})
    void approvedHospitalRolesTransferDirectlyAndPersistAllState(String role) {
        UUID currentBedId = createBed("CURRENT-" + UUID.randomUUID(), "OCCUPIED");
        UUID targetBedId = createBed("TARGET-" + UUID.randomUUID(), "AVAILABLE");
        UUID admissionId = createAdmission(currentBedId);
        publishBedPrice(targetBedId);

        authenticate(role, Set.of("IPD_BED_TRANSFER"));
        var result = transfers.transferBed(admissionId, new BedAssignmentRequest(targetBedId, "Room change"));

        assertThat(result.bedId()).isEqualTo(targetBedId);
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, currentBedId))
                .isEqualTo("CLEANING");
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, targetBedId))
                .isEqualTo("OCCUPIED");
        assertThat(jdbc.queryForObject(
                "select count(*) from bed_assignments where admission_id=? and status='ACTIVE' and bed_id=?",
                Integer.class, admissionId, targetBedId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from bed_assignments where admission_id=? and status='RELEASED' and bed_id=?",
                Integer.class, admissionId, currentBedId)).isEqualTo(1);

        authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_TRANSFER"));
        beds.completeCleaning(currentBedId);
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, currentBedId))
                .isEqualTo("AVAILABLE");
    }

    @Test
    void failureAfterReleasingTheCurrentBedRollsBackTheWholeTransfer() {
        UUID currentBedId = createBed("ROLLBACK-C-" + UUID.randomUUID().toString().substring(0, 8), "OCCUPIED");
        UUID targetBedId = createBed("ROLLBACK-T-" + UUID.randomUUID().toString().substring(0, 8), "AVAILABLE");
        UUID admissionId = createAdmission(currentBedId);
        authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_TRANSFER"));

        assertThatThrownBy(() -> transfers.transferBed(
                admissionId, new BedAssignmentRequest(targetBedId, "No effective destination tariff")))
                .isInstanceOf(BusinessValidationException.class);

        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, currentBedId))
                .isEqualTo("OCCUPIED");
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, targetBedId))
                .isEqualTo("AVAILABLE");
        assertThat(jdbc.queryForObject(
                "select count(*) from bed_assignments where admission_id=? and status='ACTIVE' and bed_id=?",
                Integer.class, admissionId, currentBedId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from bed_assignments where admission_id=? and status='RELEASED'",
                Integer.class, admissionId)).isZero();
    }

    @Test
    void concurrentTransfersCannotAssignTheSameDestinationBedTwice() throws Exception {
        UUID firstCurrentBed = createBed("CONCURRENT-A-" + UUID.randomUUID(), "OCCUPIED");
        UUID secondCurrentBed = createBed("CONCURRENT-B-" + UUID.randomUUID(), "OCCUPIED");
        UUID targetBedId = createBed("CONCURRENT-T-" + UUID.randomUUID(), "AVAILABLE");
        UUID firstAdmission = createAdmission(firstCurrentBed);
        UUID secondAdmission = createAdmission(secondCurrentBed);
        publishBedPrice(targetBedId);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Boolean> first = executor.submit(transferAfterBarrier(firstAdmission, targetBedId, ready, start));
            Future<Boolean> second = executor.submit(transferAfterBarrier(secondAdmission, targetBedId, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            start.countDown();
        }

        assertThat(jdbc.queryForObject(
                "select count(*) from bed_assignments where bed_id=? and status='ACTIVE'",
                Integer.class, targetBedId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, targetBedId))
                .isEqualTo("OCCUPIED");
    }

    private Callable<Boolean> transferAfterBarrier(
            UUID admissionId, UUID targetBedId, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_TRANSFER"));
            ready.countDown();
            try {
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent transfer barrier timed out");
                }
                transfers.transferBed(admissionId, new BedAssignmentRequest(targetBedId, "Concurrent transfer"));
                return true;
            } catch (ConflictException conflict) {
                return false;
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    private UUID createAdmission(UUID currentBedId) {
        UUID admissionId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        Instant admittedAt = Instant.now().minusSeconds(3600);
        jdbc.update("""
                insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at)
                values(?, ?, ?, ?, 'Transfer', 'Patient', 'ACTIVE', now(), now())
                """, patientId, organizationId, branchId, patientId.toString());
        jdbc.update("""
                insert into admissions(id,organization_id,branch_id,patient_id,admission_number,admitted_at,status,created_at,updated_at)
                values(?, ?, ?, ?, ?, ?, 'ADMITTED', now(), now())
                """, admissionId, organizationId, branchId, patientId, admissionId.toString(), Timestamp.from(admittedAt));
        jdbc.update("""
                insert into bed_assignments(id,admission_id,bed_id,assigned_at,status,created_at,updated_at)
                values(?, ?, ?, ?, 'ACTIVE', now(), now())
                """, UUID.randomUUID(), admissionId, currentBedId, Timestamp.from(admittedAt));
        return admissionId;
    }

    private UUID createBed(String bedNumber, String status) {
        UUID bedId = UUID.randomUUID();
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, ?, 'STANDARD', ?, true, ?, now(), now())
                """, bedId, organizationId, branchId, wardId, bedNumber, status, branchId);
        return bedId;
    }

    private void publishBedPrice(UUID bedId) {
        authenticate("HOSPITAL_OWNER", Set.of());
        Instant effectiveAt = Instant.now().minusSeconds(30);
        IpdPricingService.Row row = new IpdPricingService.Row(
                "IPD_BED", bedId, branchId, new BigDecimal("2400"),
                effectiveAt, "Transfer integration tariff", null, null);
        var preview = pricing.preview(new IpdPricingService.Batch("INITIAL", List.of(row)));
        assertThat(preview.valid()).isTrue();
        pricing.publish(preview.operationId());
    }

    private void authenticate(String role, Set<String> permissions) {
        var principal = new AuthenticatedUser(
                userId, organizationId, branchId, Set.of(role), permissions, 0);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }
}
