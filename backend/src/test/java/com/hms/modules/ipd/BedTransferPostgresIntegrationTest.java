package com.hms.modules.ipd;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.ipd.controller.BedController;
import com.hms.modules.ipd.dto.request.BedAssignmentRequest;
import com.hms.modules.ipd.service.BedAssignmentService;
import com.hms.modules.ipd.service.BedService;
import com.hms.modules.ipd.service.IpdAccommodationCalculator;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.security.AuthenticatedUser;
import com.hms.testing.PostgresTestDatabase;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    @Test
    void transferHistoryIsReconstructedFromAdjacentIntervalsAndScopedToAdmissionAndBranch() {
        UUID oldBedId = createBed("HISTORY-C-" + UUID.randomUUID(), "OCCUPIED");
        UUID targetBedId = createBed("HISTORY-T-" + UUID.randomUUID(), "AVAILABLE");
        UUID finalBedId = createBed("HISTORY-F-" + UUID.randomUUID(), "AVAILABLE");
        UUID admissionId = createAdmission(oldBedId);
        publishBedPrice(targetBedId);
        publishBedPrice(finalBedId);
        authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_TRANSFER"));

        assertThat(transfers.transferHistory(admissionId)).isEmpty();
        transfers.transferBed(admissionId, new BedAssignmentRequest(targetBedId, "Clinical requirement"));
        transfers.transferBed(admissionId, new BedAssignmentRequest(finalBedId, "Step-down care"));

        var history = transfers.transferHistory(admissionId);
        assertThat(history).hasSize(2);
        assertThat(history.getFirst().oldBed().id()).isEqualTo(oldBedId);
        assertThat(history.getFirst().oldBed().wardName()).isEqualTo("Transfer Ward");
        assertThat(history.getFirst().oldBed().roomNumber()).isEqualTo("T-101");
        assertThat(history.getFirst().oldBed().bedNumber()).startsWith("HISTORY-C-");
        assertThat(history.getFirst().newBed().id()).isEqualTo(targetBedId);
        assertThat(history.getFirst().newBed().bedNumber()).startsWith("HISTORY-T-");
        assertThat(history.getFirst().transferredAt()).isNotNull();
        assertThat(history.getFirst().reason()).isEqualTo("Clinical requirement");
        assertThat(history.getFirst().performedByUserId()).isEqualTo(userId);
        assertThat(history.getFirst().performedByName()).isEqualTo("Transfer Tester");
        assertThat(history.get(1).oldBed().id()).isEqualTo(targetBedId);
        assertThat(history.get(1).newBed().id()).isEqualTo(finalBedId);
        assertThat(history.get(1).transferredAt()).isAfterOrEqualTo(history.getFirst().transferredAt());
        assertThat(history.get(1).reason()).isEqualTo("Step-down care");

        UUID otherAdmissionId = createAdmission(createBed("OTHER-" + UUID.randomUUID(), "OCCUPIED"));
        assertThat(transfers.transferHistory(otherAdmissionId)).isEmpty();

        UUID otherBranchId = UUID.randomUUID();
        UUID otherWardId = UUID.randomUUID();
        UUID otherPatientId = UUID.randomUUID();
        UUID otherBranchAdmissionId = UUID.randomUUID();
        jdbc.update("""
                insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at)
                values(?, ?, 'Other Branch', ?, 'Asia/Kolkata', 'ACTIVE', now(), now())
                """, otherBranchId, organizationId, otherBranchId.toString());
        jdbc.update("""
                insert into facility_setup_batches(id,branch_id,setup_status,created_by,completed_at,completed_by)
                values(?, ?, 'SETUP_COMPLETED', ?, now(), ?)
                """, otherBranchId, otherBranchId, userId, userId);
        jdbc.update("""
                insert into wards(id,organization_id,branch_id,name,code,ward_type,status,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, 'Other Ward', ?, 'GENERAL', 'ACTIVE', ?, now(), now())
                """, otherWardId, organizationId, otherBranchId, otherWardId.toString(), otherBranchId);
        jdbc.update("""
                insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at)
                values(?, ?, ?, ?, 'Other', 'Patient', 'ACTIVE', now(), now())
                """, otherPatientId, organizationId, otherBranchId, otherPatientId.toString());
        jdbc.update("""
                insert into admissions(id,organization_id,branch_id,patient_id,admission_number,admitted_at,status,created_at,updated_at)
                values(?, ?, ?, ?, ?, now(), 'ADMITTED', now(), now())
                """, otherBranchAdmissionId, organizationId, otherBranchId, otherPatientId,
                otherBranchAdmissionId.toString());
        assertThatThrownBy(() -> transfers.transferHistory(otherBranchAdmissionId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> transfers.transferHistory(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void transferIntervalsAreBilledHourlyAndRepeatedPostingDoesNotDuplicateCharges() {
        UUID oldBedId = createBed("BILLING-C-" + UUID.randomUUID(), "AVAILABLE");
        UUID targetBedId = createBed("BILLING-T-" + UUID.randomUUID(), "AVAILABLE");
        Instant tariffStart = Instant.now().minusSeconds(1700);
        Instant admittedAt = Instant.now().minusSeconds(1600);
        Instant assignedAt = Instant.now().minusSeconds(1500);
        UUID oldTariffVersion = publishBedPrice(oldBedId, tariffStart, new BigDecimal("1000"));
        UUID admissionTariffVersion = publishAdmissionPrice(tariffStart);
        UUID admissionId = createAdmissionWithoutBed(admittedAt);
        var oldTariff = pricing.resolve(organizationId, "IPD_BED", oldBedId, branchId, admittedAt);
        assertThat(oldTariff.versionId()).isEqualTo(oldTariffVersion);
        authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_ASSIGN"));
        var originalAssignment = transfers.assignBedAt(
                admissionId, new BedAssignmentRequest(oldBedId, "Initial placement"), assignedAt);
        UUID oldAssignmentId = originalAssignment.id();
        assignedAt = jdbc.queryForObject(
                "select assigned_at from bed_assignments where id=?", Timestamp.class, oldAssignmentId).toInstant();
        jdbc.update("""
                insert into ipd_admission_pricing(
                    admission_id,organization_id,branch_id,tariff_version_id,amount,currency_code,locked_at)
                values(?,?,?,?,500,'INR',?)
                """, admissionId, organizationId, branchId, admissionTariffVersion, Timestamp.from(admittedAt));
        var admissionForBilling = new com.hms.modules.ipd.entity.Admission();
        admissionForBilling.setId(admissionId);
        admissionForBilling.setPatientId(jdbc.queryForObject(
                "select patient_id from admissions where id=?", UUID.class, admissionId));
        authenticate("HOSPITAL_ADMIN", Set.of(
                "PATIENT_BILL_CREATE", "PATIENT_BILL_VIEW", "PATIENT_CHARGE_CREATE"));
        billing.postAdmission(admissionForBilling,
                jdbc.queryForMap("select * from ipd_admission_pricing where admission_id=?", admissionId));
        UUID newTariffVersion = publishBedPrice(
                targetBedId, Instant.now().minusSeconds(600), new BigDecimal("2000"));

        authenticate("HOSPITAL_ADMIN", Set.of(
                "IPD_BED_TRANSFER", "PATIENT_BILL_VIEW", "PATIENT_CHARGE_CREATE", "PATIENT_BILL_CREATE"));
        var transfer = transfers.transferBed(
                admissionId, new BedAssignmentRequest(targetBedId, "Billing interval test"));
        UUID newAssignmentId = transfer.id();
        assertThat(jdbc.queryForObject("select status from admissions where id=?", String.class, admissionId))
                .isEqualTo("ADMITTED");
        assertThat(jdbc.queryForObject(
                "select ipd_tariff_version_id from bed_assignments where id=?",
                UUID.class, oldAssignmentId)).isEqualTo(oldTariffVersion);
        assertThat(jdbc.queryForObject(
                "select ipd_daily_tariff from bed_assignments where id=?",
                BigDecimal.class, oldAssignmentId)).isEqualByComparingTo("1000");
        assertThat(jdbc.queryForObject(
                "select ipd_tariff_version_id from bed_assignments where id=?",
                UUID.class, newAssignmentId)).isEqualTo(newTariffVersion);
        assertThat(jdbc.queryForObject(
                "select ipd_daily_tariff from bed_assignments where id=?",
                BigDecimal.class, newAssignmentId)).isEqualByComparingTo("2000");
        Instant transferredAt = jdbc.queryForObject(
                "select assigned_at from bed_assignments where id=?", Timestamp.class, transfer.id()).toInstant();
        Instant oldReleasedAt = jdbc.queryForObject(
                "select released_at from bed_assignments where admission_id=? and bed_id=?",
                Timestamp.class, admissionId, oldBedId).toInstant();
        assertThat(oldReleasedAt).isEqualTo(transferredAt);

        Instant dischargeAt = transferredAt.plusSeconds(3 * 3600);
        jdbc.update("update admissions set status='DISCHARGED', discharge_at=? where id=?",
                Timestamp.from(dischargeAt), admissionId);
        var preview = billing.preview(admissionId);
        assertThat(preview.get("ready")).isEqualTo(true);
        var calculation = (IpdAccommodationCalculator.Calculation) preview.get("accommodation");
        var allocations = calculation.cycles().stream()
                .flatMap(cycle -> cycle.allocations().stream())
                .toList();
        var oldAllocation = allocations.stream()
                .filter(allocation -> allocation.assignmentId().equals(oldAssignmentId))
                .findFirst().orElseThrow();
        var newAllocation = allocations.stream()
                .filter(allocation -> allocation.assignmentId().equals(newAssignmentId))
                .findFirst().orElseThrow();
        assertThat(oldAllocation.versionId()).isEqualTo(oldTariffVersion);
        assertThat(oldAllocation.dailyTariff()).isEqualByComparingTo("1000");
        assertThat(oldAllocation.start()).isEqualTo(assignedAt);
        assertThat(oldAllocation.end()).isEqualTo(transferredAt);
        assertThat(newAllocation.versionId()).isEqualTo(newTariffVersion);
        assertThat(newAllocation.dailyTariff()).isEqualByComparingTo("2000");
        assertThat(newAllocation.start()).isEqualTo(transferredAt);
        assertThat(newAllocation.end()).isEqualTo(dischargeAt);
        var expectedCalculation = IpdAccommodationCalculator.calculate(
                assignedAt,
                dischargeAt,
                List.of(
                        new IpdAccommodationCalculator.Segment(
                                oldAssignmentId, oldTariffVersion, assignedAt, transferredAt,
                                new BigDecimal("1000"), "INR"),
                        new IpdAccommodationCalculator.Segment(
                                newAssignmentId, newTariffVersion, transferredAt, dischargeAt,
                                new BigDecimal("2000"), "INR")),
                java.time.Duration.ofMinutes(120));
        assertThat(calculation.total()).isEqualByComparingTo(expectedCalculation.total());
        assertThat(oldAllocation.amount())
                .isEqualByComparingTo(expectedCalculation.cycles().getFirst().allocations().getFirst().amount());
        assertThat(newAllocation.amount())
                .isEqualByComparingTo(expectedCalculation.cycles().getFirst().allocations().get(1).amount());

        var firstPosting = billing.postCharges(admissionId);
        BigDecimal postedAccommodation = jdbc.queryForObject("""
                select c.gross_amount
                from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id
                where s.admission_id=? and s.source_key='ACCOMMODATION_CYCLE:1'
                """, BigDecimal.class, admissionId);
        assertThat(postedAccommodation).isEqualByComparingTo(expectedCalculation.total());
        int sourcesAfterFirstPosting = jdbc.queryForObject(
                "select count(*) from ipd_charge_sources where admission_id=? and source_key like 'ACCOMMODATION_CYCLE:%'",
                Integer.class, admissionId);
        var secondPosting = billing.postCharges(admissionId);
        assertThat(secondPosting).hasSize(firstPosting.size());
        assertThat(jdbc.queryForObject(
                "select count(*) from ipd_charge_sources where admission_id=? and source_key like 'ACCOMMODATION_CYCLE:%'",
                Integer.class, admissionId)).isEqualTo(sourcesAfterFirstPosting);
        assertThat(jdbc.queryForObject(
                "select count(*) from ipd_charge_sources where admission_id=? and source_key='ACCOMMODATION_CYCLE:1'",
                Integer.class, admissionId)).isEqualTo(1);
    }

    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IpdPricingService pricing;

    @Autowired
    private BedAssignmentService transfers;

    @Autowired
    private BedService beds;

    @Autowired
    private IpdBillingService billing;

    private UUID organizationId;
    private UUID branchId;
    private UUID userId;
    private UUID wardId;
    private UUID roomId;
    private MockMvc bedApi;

    @BeforeEach
    void setUp() {
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        userId = UUID.randomUUID();
        wardId = UUID.randomUUID();
        roomId = UUID.randomUUID();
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
        jdbc.update("""
                insert into rooms(id,organization_id,branch_id,ward_id,room_number,room_type,status,capacity,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, 'T-101', 'GENERAL', 'ACTIVE', 4, ?, now(), now())
                """, roomId, organizationId, branchId, wardId, branchId);
        authenticate("HOSPITAL_OWNER", Set.of());
        bedApi = MockMvcBuilders.standaloneSetup(new BedController(beds)).build();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RECEPTIONIST", "HOSPITAL_ADMIN"})
    void approvedHospitalRolesTransferDirectlyAndPersistAllState(String role) throws Exception {
        UUID currentBedId = createBed("CURRENT-" + UUID.randomUUID(), "OCCUPIED");
        UUID targetBedId = createBed("TARGET-" + UUID.randomUUID(), "AVAILABLE");
        UUID otherBranchBedId = createAvailableBedInOtherBranch();
        UUID otherOrganizationBedId = createAvailableBedInOtherOrganization();
        publishBedPrice(currentBedId);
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
        var oldAssignment = jdbc.queryForMap(
                "select released_at,release_reason from bed_assignments where admission_id=? and bed_id=?",
                admissionId, currentBedId);
        var newAssignment = jdbc.queryForMap(
                "select assigned_at,assigned_by from bed_assignments where admission_id=? and bed_id=?",
                admissionId, targetBedId);
        assertThat(((Timestamp) oldAssignment.get("released_at")).toInstant())
                .isEqualTo(((Timestamp) newAssignment.get("assigned_at")).toInstant());
        assertThat(oldAssignment.get("release_reason")).isEqualTo("Room change");
        assertThat(newAssignment.get("assigned_by")).isEqualTo(userId);
        assertThat(jdbc.queryForObject("select status from admissions where id=?", String.class, admissionId))
                .isEqualTo("ADMITTED");

        authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_TRANSFER"));
        assertThat(availableBedIds())
                .doesNotContain(currentBedId, otherBranchBedId, otherOrganizationBedId);
        bedApi.perform(post("/api/v1/beds/{id}/cleaning-complete", currentBedId))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, currentBedId))
                .isEqualTo("AVAILABLE");
        assertThat(availableBedIds())
                .contains(currentBedId)
                .doesNotContain(otherBranchBedId, otherOrganizationBedId);

        UUID subsequentCurrentBedId = createBed("SUBSEQUENT-" + UUID.randomUUID(), "OCCUPIED");
        publishBedPrice(subsequentCurrentBedId);
        UUID subsequentAdmissionId = createAdmission(subsequentCurrentBedId);
        authenticate("HOSPITAL_ADMIN", Set.of("IPD_BED_TRANSFER"));
        var subsequentTransfer = transfers.transferBed(
                subsequentAdmissionId, new BedAssignmentRequest(currentBedId, "Reuse cleaned bed"));
        assertThat(subsequentTransfer.bedId()).isEqualTo(currentBedId);
        assertThat(jdbc.queryForObject("select status from beds where id=?", String.class, currentBedId))
                .isEqualTo("OCCUPIED");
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
        return createAdmission(currentBedId, Instant.now().minusSeconds(3600));
    }

    private UUID createAdmission(UUID currentBedId, Instant admittedAt) {
        UUID admissionId = createAdmissionWithoutBed(admittedAt);
        jdbc.update("""
                insert into bed_assignments(id,admission_id,bed_id,assigned_at,status,created_at,updated_at)
                values(?, ?, ?, ?, 'ACTIVE', now(), now())
                """, UUID.randomUUID(), admissionId, currentBedId, Timestamp.from(admittedAt));
        return admissionId;
    }

    private UUID createAdmissionWithoutBed(Instant admittedAt) {
        UUID admissionId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        jdbc.update("""
                insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at)
                values(?, ?, ?, ?, 'Transfer', 'Patient', 'ACTIVE', now(), now())
                """, patientId, organizationId, branchId, patientId.toString());
        jdbc.update("""
                insert into admissions(id,organization_id,branch_id,patient_id,admission_number,admitted_at,status,created_at,updated_at)
                values(?, ?, ?, ?, ?, ?, 'ADMITTED', now(), now())
                """, admissionId, organizationId, branchId, patientId, admissionId.toString(), Timestamp.from(admittedAt));
        return admissionId;
    }

    private UUID createBed(String bedNumber, String status) {
        UUID bedId = UUID.randomUUID();
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, ?, ?, 'STANDARD', ?, true, ?, now(), now())
                """, bedId, organizationId, branchId, wardId, roomId, bedNumber, status, branchId);
        return bedId;
    }

    private UUID createAvailableBedInOtherBranch() {
        UUID otherBranchId = UUID.randomUUID();
        UUID otherWardId = UUID.randomUUID();
        UUID otherRoomId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        jdbc.update("""
                insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at)
                values(?, ?, 'Other Transfer Branch', ?, 'Asia/Kolkata', 'ACTIVE', now(), now())
                """, otherBranchId, organizationId, otherBranchId.toString());
        jdbc.update("""
                insert into facility_setup_batches(id,branch_id,setup_status,created_by,completed_at,completed_by)
                values(?, ?, 'SETUP_COMPLETED', ?, now(), ?)
                """, otherBranchId, otherBranchId, userId, userId);
        jdbc.update("""
                insert into wards(id,organization_id,branch_id,name,code,ward_type,status,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, 'Other Transfer Ward', ?, 'GENERAL', 'ACTIVE', ?, now(), now())
                """, otherWardId, organizationId, otherBranchId, otherWardId.toString(), otherBranchId);
        jdbc.update("""
                insert into rooms(id,organization_id,branch_id,ward_id,room_number,room_type,status,capacity,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, 'OTHER-101', 'GENERAL', 'ACTIVE', 4, ?, now(), now())
                """, otherRoomId, organizationId, otherBranchId, otherWardId, otherBranchId);
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, ?, ?, 'STANDARD', 'AVAILABLE', true, ?, now(), now())
                """, bedId, organizationId, otherBranchId, otherWardId, otherRoomId,
                "OTHER-BRANCH-" + bedId, otherBranchId);
        publishBedPrice(bedId, otherBranchId, Instant.now().minusSeconds(30), new BigDecimal("2400"));
        return bedId;
    }

    private UUID createAvailableBedInOtherOrganization() {
        UUID otherOrganizationId = UUID.randomUUID();
        UUID otherBranchId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID otherWardId = UUID.randomUUID();
        UUID otherRoomId = UUID.randomUUID();
        UUID bedId = UUID.randomUUID();
        jdbc.update("""
                insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at)
                values(?, 'Other Transfer Hospital', ?, ?, ?, 'Asia/Kolkata', 'INR', 'ACTIVE', now(), now())
                """, otherOrganizationId, otherOrganizationId.toString(),
                otherOrganizationId.toString().replace("-", ""), otherOrganizationId + "@transfer.invalid");
        jdbc.update("""
                insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at)
                values(?, ?, 'Other Organization Branch', ?, 'Asia/Kolkata', 'ACTIVE', now(), now())
                """, otherBranchId, otherOrganizationId, otherBranchId.toString());
        jdbc.update("""
                insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at)
                values(?, ?, 'Other', 'Owner', ?, 'ACTIVE', 'ACTIVE', now(), now())
                """, otherUserId, otherOrganizationId, otherUserId + "@transfer.invalid");
        jdbc.update("""
                insert into facility_setup_batches(id,branch_id,setup_status,created_by,completed_at,completed_by)
                values(?, ?, 'SETUP_COMPLETED', ?, now(), ?)
                """, otherBranchId, otherBranchId, otherUserId, otherUserId);
        jdbc.update("""
                insert into wards(id,organization_id,branch_id,name,code,ward_type,status,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, 'Other Organization Ward', ?, 'GENERAL', 'ACTIVE', ?, now(), now())
                """, otherWardId, otherOrganizationId, otherBranchId, otherWardId.toString(), otherBranchId);
        jdbc.update("""
                insert into rooms(id,organization_id,branch_id,ward_id,room_number,room_type,status,capacity,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, 'OTHER-201', 'GENERAL', 'ACTIVE', 4, ?, now(), now())
                """, otherRoomId, otherOrganizationId, otherBranchId, otherWardId, otherBranchId);
        jdbc.update("""
                insert into beds(id,organization_id,branch_id,ward_id,room_id,bed_number,bed_type,status,active,facility_setup_id,created_at,updated_at)
                values(?, ?, ?, ?, ?, ?, 'STANDARD', 'AVAILABLE', true, ?, now(), now())
                """, bedId, otherOrganizationId, otherBranchId, otherWardId, otherRoomId,
                "OTHER-ORG-" + bedId, otherBranchId);

        authenticate(otherUserId, otherOrganizationId, otherBranchId, "HOSPITAL_OWNER", Set.of());
        IpdPricingService.Row row = new IpdPricingService.Row(
                "IPD_BED", bedId, otherBranchId, new BigDecimal("2400"),
                Instant.now().minusSeconds(30), "Other organization test tariff", null, null);
        var preview = pricing.preview(new IpdPricingService.Batch("INITIAL", List.of(row)));
        assertThat(preview.valid()).isTrue();
        pricing.publish(preview.operationId());
        return bedId;
    }

    private void publishBedPrice(UUID bedId) {
        publishBedPrice(bedId, Instant.now().minusSeconds(30));
    }

    private UUID publishBedPrice(UUID bedId, Instant effectiveAt) {
        return publishBedPrice(bedId, effectiveAt, new BigDecimal("2400"));
    }

    private UUID publishBedPrice(UUID bedId, Instant effectiveAt, BigDecimal amount) {
        return publishBedPrice(bedId, branchId, effectiveAt, amount);
    }

    private UUID publishBedPrice(UUID bedId, UUID tariffBranchId, Instant effectiveAt, BigDecimal amount) {
        authenticate("HOSPITAL_OWNER", Set.of());
        IpdPricingService.Row row = new IpdPricingService.Row(
                "IPD_BED", bedId, tariffBranchId, amount,
                effectiveAt, "Transfer integration tariff", null, null);
        var preview = pricing.preview(new IpdPricingService.Batch("INITIAL", List.of(row)));
        assertThat(preview.valid()).isTrue();
        pricing.publish(preview.operationId());
        return pricing.resolve(organizationId, "IPD_BED", bedId, tariffBranchId, effectiveAt).versionId();
    }

    private UUID publishAdmissionPrice(Instant effectiveAt) {
        authenticate("HOSPITAL_OWNER", Set.of());
        IpdPricingService.Row row = new IpdPricingService.Row(
                "IPD_ADMISSION", organizationId, null, new BigDecimal("500"),
                effectiveAt, "Transfer integration admission tariff", null, null);
        var preview = pricing.preview(new IpdPricingService.Batch("INITIAL", List.of(row)));
        assertThat(preview.valid()).isTrue();
        pricing.publish(preview.operationId());
        return pricing.resolve(organizationId, "IPD_ADMISSION", organizationId, branchId, effectiveAt).versionId();
    }

    private void authenticate(String role, Set<String> permissions) {
        authenticate(userId, organizationId, branchId, role, permissions);
    }

    private void authenticate(
            UUID actorId, UUID actorOrganizationId, UUID actorBranchId, String role, Set<String> permissions) {
        var principal = new AuthenticatedUser(
                actorId, actorOrganizationId, actorBranchId, Set.of(role), permissions, 0);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    private Set<UUID> availableBedIds() throws Exception {
        String response = bedApi.perform(get("/api/v1/beds/available"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Set<UUID> bedIds = new HashSet<>();
        objectMapper.readTree(response).path("data").path("content")
                .forEach(bed -> bedIds.add(UUID.fromString(bed.path("id").asText())));
        return bedIds;
    }
}
