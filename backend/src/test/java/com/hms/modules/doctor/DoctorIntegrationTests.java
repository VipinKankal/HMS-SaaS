package com.hms.modules.doctor;

import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthenticatedUser;
import com.hms.modules.doctor.dto.request.DoctorFeeRequest;
import com.hms.modules.doctor.dto.request.DoctorScheduleRequest;
import com.hms.modules.doctor.dto.response.DoctorProfileResponse;
import com.hms.modules.doctor.dto.response.DoctorScheduleResponse;
import com.hms.modules.doctor.service.DoctorAvailabilityService;
import com.hms.modules.doctor.service.DoctorFeeService;
import com.hms.modules.doctor.service.DoctorPortalService;
import com.hms.modules.doctor.service.DoctorProfileService;
import com.hms.modules.doctor.service.DoctorScheduleService;

@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN" })
@EnabledIf("databaseAvailable")
class DoctorIntegrationTests {
    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        PostgresTestDatabase.configure(properties);
    }

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    DoctorScheduleService schedules;
    @Autowired
    DoctorProfileService profiles;
    @Autowired
    DoctorFeeService fees;
    @Autowired
    DoctorAvailabilityService availability;
    @Autowired
    DoctorPortalService portal;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void scheduleCreateRejectsDepartmentFromAnotherBranchOrOrganization() {
        Fixture fix = fixture();
        UUID otherBranchDepartment = insertDepartment(fix.organization(), fix.otherBranch());
        UUID otherOrgDepartment = insertDepartment(UUID.randomUUID(), fix.branch());
        authenticate(fix, Set.of("DOCTOR_VIEW", "DOCTOR_UPDATE"));
        var request = scheduleRequest(fix.branch(), otherBranchDepartment, (short) 1, LocalTime.of(9, 0),
                LocalTime.of(10, 0));
        assertThatThrownBy(() -> schedules.create(fix.doctor(), request))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(e -> assertThat(((BusinessValidationException) e).getCode())
                        .isEqualTo("DEPARTMENT_NOT_IN_BRANCH"));
        assertThatThrownBy(() -> schedules.create(fix.doctor(),
                scheduleRequest(fix.branch(), otherOrgDepartment, (short) 1, LocalTime.of(9, 0), LocalTime.of(10, 0))))
                .isInstanceOf(BusinessValidationException.class);
        assertThat(countSchedules(fix.doctor())).isZero();
    }

    @Test
    void scheduleCreatePersistsValidDepartmentScopedToBranchAndAudits() {
        Fixture fix = fixture();
        UUID dept = insertDepartment(fix.organization(), fix.branch());
        authenticate(fix, Set.of("DOCTOR_VIEW", "DOCTOR_UPDATE"));
        DoctorScheduleResponse created = schedules.create(fix.doctor(),
                scheduleRequest(fix.branch(), dept, (short) 1, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        assertThat(countSchedules(fix.doctor())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT department_id FROM doctor_schedules WHERE id = ?", UUID.class,
                created.id())).isEqualTo(dept);
        Integer audits = jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module = 'DOCTOR' AND entity_id = ? AND action = 'DOCTORSCHEDULE_CHANGED'",
                Integer.class, created.id());
        assertThat(audits).isEqualTo(1);
    }

    @Test
    void profileStatusChangeMutatesStatusAndPersistsAuditEvidence() {
        Fixture fix = fixture();
        UUID user = insertUser(fix.organization());
        UUID doctor = insertDoctor(user);
        jdbc.update(
                "insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, fix.organization(), fix.branch(), fix.user());
        authenticate(fix, Set.of("DOCTOR_VIEW", "DOCTOR_UPDATE"));
        DoctorProfileResponse updated = profiles.updateStatus(doctor, "INACTIVE");
        assertThat(updated.status()).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT status FROM doctor_profiles WHERE id = ?", String.class, doctor))
                .isEqualTo("INACTIVE");
        Integer audits = jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module = 'DOCTOR' AND entity_id = ? AND entity_type = 'DoctorProfileStatusChanged'",
                Integer.class, doctor);
        assertThat(audits).isEqualTo(1);
    }

    @Test
    void foreignOrganizationDoctorIsNotVisibleToOtherTenant() {
        UUID orgB = UUID.randomUUID();
        UUID userB = insertUser(orgB);
        UUID doctorB = insertDoctor(userB);
        Fixture fix = fixture();
        authenticate(fix, Set.of("DOCTOR_VIEW"));
        assertThatThrownBy(() -> profiles.get(doctorB)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void adminCannotWriteDoctorFeesEvenWithDoctorUpdatePermission() {
        Fixture fix = fixture();
        UUID foreignType = insertAppointmentType(fix.organization(), fix.branch());
        authenticate(fix, Set.of("DOCTOR_VIEW", "DOCTOR_UPDATE"));
        var request = new DoctorFeeRequest(fix.branch(), foreignType, new BigDecimal("500.0000"), "INR", Instant.now(),
                null, "ACTIVE");
        assertThatThrownBy(() -> fees.create(fix.doctor(), request))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM doctor_fees WHERE doctor_id = ?", Integer.class,
                fix.doctor())).isZero();
    }

    @Test
    void availabilityHonorsScheduleLeaveAndBlockedSlot() {
        Fixture fix = fixture();
        UUID dept = insertDepartment(fix.organization(), fix.branch());
        LocalDate day = LocalDate.of(2030, 6, 3);
        UUID scheduleRow = UUID.randomUUID();
        jdbc.update(
                "insert into doctor_schedules(id,doctor_id,branch_id,department_id,day_of_week,start_time,end_time,status,created_at,updated_at) values (?,?,?,?,?,?,?,'ACTIVE',now(),now())",
                scheduleRow, fix.doctor(), fix.branch(), dept, day.getDayOfWeek().getValue(),
                java.sql.Time.valueOf(LocalTime.of(9, 0)), java.sql.Time.valueOf(LocalTime.of(17, 0)));
        Instant slotStart = day.atTime(10, 0).atZone(ZoneId.of(fix.timezone())).toInstant();
        Instant slotEnd = slotStart.plusSeconds(1800);
        authenticate(fix, Set.of("DOCTOR_VIEW"));
        assertThat(availability.isAvailable(fix.doctor(), slotStart, slotEnd)).isTrue();
        jdbc.update(
                "insert into doctor_leaves(id,doctor_id,branch_id,start_at,end_at,status,created_at,updated_at) values (?,?,?,?,?,'ACTIVE',now(),now())",
                UUID.randomUUID(), fix.doctor(), fix.branch(), Timestamp.from(slotStart.minusSeconds(3600)),
                Timestamp.from(slotEnd.plusSeconds(3600)));
        assertThat(availability.isAvailable(fix.doctor(), slotStart, slotEnd)).isFalse();
        jdbc.update("delete from doctor_leaves where doctor_id = ?", fix.doctor());
        jdbc.update(
                "insert into doctor_blocked_slots(id,doctor_id,branch_id,start_at,end_at,status,created_at,updated_at) values (?,?,?,?,?,'ACTIVE',now(),now())",
                UUID.randomUUID(), fix.doctor(), fix.branch(), Timestamp.from(slotStart.minusSeconds(60)),
                Timestamp.from(slotEnd.plusSeconds(60)));
        assertThat(availability.isAvailable(fix.doctor(), slotStart, slotEnd)).isFalse();
    }

    @Test
    void availabilityReturnsFalseWhenDoctorHasNoSchedule() {
        Fixture fix = fixture();
        authenticate(fix, Set.of("DOCTOR_VIEW"));
        Instant slotStart = LocalDate.of(2030, 6, 4).atTime(10, 0).atZone(ZoneId.of(fix.timezone())).toInstant();
        assertThat(availability.isAvailable(fix.doctor(), slotStart, slotStart.plusSeconds(1800))).isFalse();
    }

    @Test
    void dashboardCountsAndVisitedThisMonthFilterUseScopedLiveRecords() {
        Fixture fix = fixture();
        UUID visitedPatient = insertDiagnosticPatient(fix.organization(), fix.branch(), "UHID-DASH-VISITED");
        UUID upcomingPatient = insertDiagnosticPatient(fix.organization(), fix.branch(), "UHID-DASH-UPCOMING");
        jdbc.update(
                "insert into appointments(id,organization_id,branch_id,patient_id,doctor_id,status,created_at,updated_at) values(?,?,?,?,?,'WAITING',now(),now())",
                UUID.randomUUID(), fix.organization(), fix.branch(), visitedPatient, fix.doctor());
        jdbc.update(
                "insert into appointments(id,organization_id,branch_id,patient_id,doctor_id,status,created_at,updated_at) values(?,?,?,?,?,'CONFIRMED',now(),now())",
                UUID.randomUUID(), fix.organization(), fix.branch(), upcomingPatient, fix.doctor());
        jdbc.update(
                "insert into opd_visits(id,organization_id,branch_id,patient_id,doctor_id,status,completed_at,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now(),now())",
                UUID.randomUUID(), fix.organization(), fix.branch(), visitedPatient, fix.user());
        authenticate(fix, Set.of("APPOINTMENT_VIEW"));

        var summary = portal.dashboardSummary();
        var visited = portal.listPatients(0, 7, null, "VISITED_THIS_MONTH");

        assertThat(summary.assignedPatients()).isEqualTo(2);
        assertThat(summary.appointments()).isEqualTo(2);
        assertThat(summary.pendingConsults()).isEqualTo(1);
        assertThat(summary.completedToday()).isEqualTo(1);
        assertThat(visited.content()).extracting("patientId").containsExactly(visitedPatient);
    }

    @Test
    void diagnosticScopeIncludesOwnAndAssignedPatientsAndAddsOtherDoctorsOnlyInAllBranch() {
        Fixture fix = fixture();
        UUID patient = insertDiagnosticPatient(fix.organization(), fix.branch(), "UHID-DIAG-1");
        UUID otherDoctorUser = insertUser(fix.organization());
        UUID otherDoctor = insertDoctor(otherDoctorUser);
        UUID labTest = UUID.randomUUID();
        UUID labOrder = UUID.randomUUID();
        UUID labItem = UUID.randomUUID();
        UUID labReport = UUID.randomUUID();
        UUID procedure = UUID.randomUUID();
        UUID radiologyOrder = UUID.randomUUID();
        UUID study = UUID.randomUUID();
        UUID radiologyReport = UUID.randomUUID();
        jdbc.update(
                "insert into lab_test_masters(id,organization_id,name,code,status,created_at,updated_at) values(?,?, 'CBC', ?,'ACTIVE',now(),now())",
                labTest, fix.organization(), labTest.toString());
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,order_number,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'COMPLETED',now()-interval '2 days',now(),now())",
                labOrder, fix.organization(), fix.branch(), patient, fix.user(), labOrder.toString());
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','COMPLETED',now(),now())",
                labItem, labOrder, labTest);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','COMPLETED',now(),now())",
                UUID.randomUUID(), labOrder, labTest);
        jdbc.update(
                "insert into lab_reports(id,lab_order_id,status,generated_at,finalized_at,created_at,updated_at) values(?,?,'FINALIZED',now()-interval '2 days',now()-interval '2 days',now(),now())",
                labReport, labOrder);
        jdbc.update(
                "insert into lab_results(id,lab_order_item_id,status,result_summary,entered_at,finalized_at,created_at,updated_at) values(?,?, 'FINALIZED','Normal',now()-interval '2 days',now()-interval '2 days',now(),now())",
                UUID.randomUUID(), labItem);
        jdbc.update(
                "insert into radiology_procedures(id,organization_id,name,code,status,created_at,updated_at) values(?,?, 'Chest X-Ray', ?,'ACTIVE',now(),now())",
                procedure, fix.organization(), procedure.toString());
        jdbc.update(
                "insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'COMPLETED',now()-interval '1 day',now(),now())",
                radiologyOrder, fix.organization(), fix.branch(), patient, procedure, otherDoctorUser);
        jdbc.update(
                "insert into radiology_studies(id,radiology_order_id,procedure_id,status,performed_at,completed_at,created_at,updated_at) values(?,?,?,'COMPLETED',now()-interval '1 day',now()-interval '1 day',now(),now())",
                study, radiologyOrder, procedure);
        jdbc.update(
                "insert into radiology_reports(id,radiology_study_id,findings,impression,status,finalized_at,created_at,updated_at) values(?,?,'No acute findings','Normal','FINALIZED',now()-interval '1 day',now(),now())",
                radiologyReport, study);
        jdbc.update(
                "insert into appointments(id,organization_id,branch_id,patient_id,doctor_id,status,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now())",
                UUID.randomUUID(), fix.organization(), fix.branch(), patient, fix.doctor());

        UUID unstudiedPatient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-UNSTUDIED-RAD");
        UUID unstudiedOrder = UUID.randomUUID();
        jdbc.update(
                "insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'ORDERED',now(),now(),now())",
                unstudiedOrder, fix.organization(), fix.branch(), unstudiedPatient, procedure, otherDoctor);

        UUID unassignedPatient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-UNASSIGNED");
        UUID unassignedOrder = UUID.randomUUID();
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now(),now())",
                unassignedOrder, fix.organization(), fix.branch(), unassignedPatient, otherDoctorUser);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','COMPLETED',now(),now())",
                UUID.randomUUID(), unassignedOrder, labTest);

        UUID linkedPatient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-LINKED");
        UUID linkedVisit = UUID.randomUUID();
        UUID linkedOrder = UUID.randomUUID();
        UUID linkedItem = UUID.randomUUID();
        UUID linkedReport = UUID.randomUUID();
        UUID linkedRadiologyPatient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-LINKED-RAD");
        UUID linkedRadiologyVisit = UUID.randomUUID();
        UUID linkedRadiologyOrder = UUID.randomUUID();
        UUID linkedStudy = UUID.randomUUID();
        UUID linkedRadiologyReport = UUID.randomUUID();
        jdbc.update(
                "insert into opd_visits(id,organization_id,branch_id,patient_id,doctor_id,status,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now())",
                linkedVisit, fix.organization(), fix.branch(), linkedPatient, otherDoctor);
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,opd_visit_id,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now(),now())",
                linkedOrder, fix.organization(), fix.branch(), linkedPatient, linkedVisit);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','COMPLETED',now(),now())",
                linkedItem, linkedOrder, labTest);
        jdbc.update(
                "insert into lab_reports(id,lab_order_id,status,generated_at,finalized_at,created_at,updated_at) values(?,?,'FINALIZED',now(),now(),now(),now())",
                linkedReport, linkedOrder);
        jdbc.update(
                "insert into opd_visits(id,organization_id,branch_id,patient_id,doctor_id,status,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now())",
                linkedRadiologyVisit, fix.organization(), fix.branch(), linkedRadiologyPatient, otherDoctor);
        jdbc.update(
                "insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,opd_visit_id,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'COMPLETED',now(),now(),now())",
                linkedRadiologyOrder, fix.organization(), fix.branch(), linkedRadiologyPatient,
                procedure, linkedRadiologyVisit);
        jdbc.update(
                "insert into radiology_studies(id,radiology_order_id,procedure_id,status,performed_at,completed_at,created_at,updated_at) values(?,?,?,'COMPLETED',now(),now(),now(),now())",
                linkedStudy, linkedRadiologyOrder, procedure);
        jdbc.update(
                "insert into radiology_reports(id,radiology_study_id,findings,impression,status,finalized_at,created_at,updated_at) values(?,?,'No acute findings','Normal','FINALIZED',now(),now(),now())",
                linkedRadiologyReport, linkedStudy);

        UUID ownerlessPatient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-OWNERLESS");
        UUID nonDoctorUser = insertUser(fix.organization());
        UUID ownerlessOrder = UUID.randomUUID();
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now(),now())",
                ownerlessOrder, fix.organization(), fix.branch(), ownerlessPatient, nonDoctorUser);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','COMPLETED',now(),now())",
                UUID.randomUUID(), ownerlessOrder, labTest);

        UUID orderedPatient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-ORDERED");
        UUID doctorOrderedOrder = UUID.randomUUID();
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,'COMPLETED',now(),now(),now())",
                doctorOrderedOrder, fix.organization(), fix.branch(), orderedPatient, fix.user());
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CMP','COMPLETED',now(),now())",
                UUID.randomUUID(), doctorOrderedOrder, labTest);

        UUID otherBranchPatient = insertDiagnosticPatient(
                fix.organization(), fix.otherBranch(), "UHID-DIAG-2");
        UUID otherBranchOrder = UUID.randomUUID();
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,status,ordered_at,created_at,updated_at) values(?,?,?,?,'COMPLETED',now(),now(),now())",
                otherBranchOrder, fix.organization(), fix.otherBranch(), otherBranchPatient);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','COMPLETED',now(),now())",
                UUID.randomUUID(), otherBranchOrder, labTest);

        authenticate(fix, Set.of("DOCTOR_CLINICAL_RECORD_VIEW"));
        var allDepartments = portal.listDiagnostics(0, 7, null, null);

        assertThat(allDepartments.totalElements()).isEqualTo(2);
        assertThat(allDepartments.content()).filteredOn(item -> item.patientId().equals(patient))
                .singleElement().satisfies(item -> {
            assertThat(item.patientId()).isEqualTo(patient);
            assertThat(item.patientMrn()).isEqualTo("UHID-DIAG-1");
            assertThat(item.latestTest()).isEqualTo("CBC");
            assertThat(item.department()).isEqualTo("PATHOLOGY");
            assertThat(item.recordCount()).isEqualTo(2);
            assertThat(item.reportCount()).isEqualTo(1);
            assertThat(item.crossDoctor()).isFalse();
            assertThat(item.orderingDoctorId()).isEqualTo(fix.doctor());
            assertThat(item.orderId()).isEqualTo(labOrder);
        });
        assertThat(allDepartments.content()).extracting(item -> item.patientId())
                .contains(patient, orderedPatient)
                .doesNotContain(
                        unassignedPatient, linkedPatient, linkedRadiologyPatient, unstudiedPatient,
                        ownerlessPatient, otherBranchPatient);

        var pathology = portal.listDiagnostics(0, 7, "Pathology", "CBC");
        assertThat(pathology.totalElements()).isEqualTo(1);
        assertThat(pathology.content()).singleElement().satisfies(item -> {
            assertThat(item.latestTest()).isEqualTo("CBC");
            assertThat(item.department()).isEqualTo("PATHOLOGY");
            assertThat(item.recordCount()).isEqualTo(2);
            assertThat(item.reportCount()).isEqualTo(1);
            assertThat(item.crossDoctor()).isFalse();
        });

        var allBranch = portal.listDiagnostics(0, 7, null, null, "ALL_BRANCH");
        assertThat(allBranch.totalElements()).isEqualTo(7);
        assertThat(allBranch.content()).extracting(item -> item.patientId())
                .contains(patient, unassignedPatient, linkedPatient, linkedRadiologyPatient,
                        ownerlessPatient, orderedPatient, unstudiedPatient)
                .doesNotContain(otherBranchPatient);
        assertThat(allBranch.content()).filteredOn(item -> item.patientId().equals(patient))
                .singleElement().satisfies(item -> {
            assertThat(item.latestTest()).isEqualTo("Chest X-Ray");
            assertThat(item.department()).isEqualTo("RADIOLOGY");
            assertThat(item.crossDoctor()).isTrue();
            assertThat(item.orderingDoctorId()).isEqualTo(otherDoctor);
            assertThat(item.reportId()).isEqualTo(radiologyReport);
            assertThat(item.orderId()).isEqualTo(radiologyOrder);
        });
        assertThat(allBranch.content()).filteredOn(item -> item.patientId().equals(unstudiedPatient))
                .singleElement().satisfies(item -> {
            assertThat(item.latestTest()).isEqualTo("Chest X-Ray");
            assertThat(item.department()).isEqualTo("RADIOLOGY");
            assertThat(item.latestResult()).isNull();
            assertThat(item.crossDoctor()).isTrue();
            assertThat(item.orderingDoctorId()).isEqualTo(otherDoctor);
            assertThat(item.orderId()).isEqualTo(unstudiedOrder);
            assertThat(item.reportId()).isNull();
        });
        assertThat(allBranch.content()).filteredOn(item -> item.patientId().equals(linkedPatient))
                .singleElement().satisfies(item -> {
            assertThat(item.crossDoctor()).isTrue();
            assertThat(item.orderingDoctorId()).isEqualTo(otherDoctor);
            assertThat(item.orderingDoctorName()).isEqualTo("Doctor Test");
            assertThat(item.orderId()).isEqualTo(linkedOrder);
            assertThat(item.reportId()).isEqualTo(linkedReport);
        });
        assertThat(allBranch.content()).filteredOn(item -> item.patientId().equals(linkedRadiologyPatient))
                .singleElement().satisfies(item -> {
            assertThat(item.crossDoctor()).isTrue();
            assertThat(item.orderingDoctorId()).isEqualTo(otherDoctor);
            assertThat(item.orderingDoctorName()).isEqualTo("Doctor Test");
            assertThat(item.orderId()).isEqualTo(linkedRadiologyOrder);
            assertThat(item.reportId()).isEqualTo(linkedRadiologyReport);
        });
        assertThat(allBranch.content()).filteredOn(item -> item.patientId().equals(ownerlessPatient))
                .singleElement().satisfies(item -> {
            assertThat(item.orderingDoctorId()).isNull();
            assertThat(item.orderingDoctorName()).isEqualTo("Unknown/external");
            assertThat(item.crossDoctor()).isTrue();
        });

        UUID sessionId = UUID.randomUUID();
        authenticate(fix, Set.of("DOCTOR_CLINICAL_RECORD_VIEW"), sessionId);
        portal.recordDiagnosticView(patient, radiologyReport, radiologyOrder, "RADIOLOGY");
        portal.recordDiagnosticView(patient, radiologyReport, radiologyOrder, "RADIOLOGY");
        portal.recordDiagnosticView(linkedPatient, linkedReport, linkedOrder, "PATHOLOGY");
        portal.recordDiagnosticView(linkedPatient, linkedReport, linkedOrder, "PATHOLOGY");
        portal.recordDiagnosticView(
                linkedRadiologyPatient, linkedRadiologyReport, linkedRadiologyOrder, "RADIOLOGY");
        portal.recordDiagnosticView(
                linkedRadiologyPatient, linkedRadiologyReport, linkedRadiologyOrder, "RADIOLOGY");
        portal.recordDiagnosticView(ownerlessPatient, null, ownerlessOrder, "PATHOLOGY");
        portal.recordDiagnosticView(ownerlessPatient, null, ownerlessOrder, "PATHOLOGY");
        portal.recordDiagnosticView(unstudiedPatient, null, unstudiedOrder, "RADIOLOGY");
        portal.recordDiagnosticView(unstudiedPatient, null, unstudiedOrder, "RADIOLOGY");
        Integer accessAudits = jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=?",
                Integer.class, radiologyReport, sessionId);
        assertThat(accessAudits).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=? AND new_values->>'ordering_doctor_id'=?",
                Integer.class, linkedReport, sessionId, otherDoctor.toString())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=? AND new_values->>'ordering_doctor_id'=?",
                Integer.class, linkedRadiologyReport, sessionId, otherDoctor.toString())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=?",
                Integer.class, ownerlessOrder, sessionId)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT new_values->>'ordering_doctor_attribution' FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=?",
                String.class, ownerlessOrder, sessionId)).isEqualTo("UNKNOWN_OR_EXTERNAL");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=? AND new_values->>'access_scope'='CROSS_DOCTOR_READ_ONLY' AND new_values->>'ordering_doctor_id'=?",
                Integer.class, unstudiedOrder, sessionId, otherDoctor.toString())).isEqualTo(1);
        String auditDetails = jdbc.queryForObject(
                "SELECT concat_ws('|', new_values->>'viewer_doctor_id', new_values->>'ordering_doctor_id', new_values->>'patient_id', new_values->>'report_id', new_values->>'order_id', new_values->>'organization_id', new_values->>'branch_id', new_values->>'access_scope') FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=?",
                String.class, radiologyReport, sessionId);
        assertThat(auditDetails).isEqualTo(String.join("|",
                fix.doctor().toString(), otherDoctor.toString(), patient.toString(),
                radiologyReport.toString(), radiologyOrder.toString(),
                fix.organization().toString(), fix.branch().toString(), "CROSS_DOCTOR_READ_ONLY"));
        assertThat(jdbc.queryForObject(
                "SELECT created_at IS NOT NULL FROM audit_logs WHERE module='DOCTOR' AND action='CROSS_DOCTOR_REPORT_VIEWED' AND entity_id=? AND session_id=?",
                Boolean.class, radiologyReport, sessionId)).isTrue();
    }

    @Test
    void diagnosticScopeRequiresOrderOrVisitOwnershipNotPatientAppointment() {
        Fixture fix = fixture();
        UUID patient = insertDiagnosticPatient(
                fix.organization(), fix.branch(), "UHID-DIAG-APPOINTMENT-CROSS-DOCTOR");
        UUID otherDoctorUser = insertUser(fix.organization());
        UUID otherDoctor = insertDoctor(otherDoctorUser);
        UUID labTest = UUID.randomUUID();
        UUID labOrder = UUID.randomUUID();
        UUID labItem = UUID.randomUUID();
        UUID procedure = UUID.randomUUID();
        UUID radiologyOrder = UUID.randomUUID();

        jdbc.update(
                "insert into appointments(id,organization_id,branch_id,patient_id,doctor_id,status,created_at,updated_at) values(?,?,?,?,?,'CONFIRMED',now(),now())",
                UUID.randomUUID(), fix.organization(), fix.branch(), patient, fix.doctor());
        jdbc.update(
                "insert into lab_test_masters(id,organization_id,name,code,status,created_at,updated_at) values(?,?, 'CBC', ?,'ACTIVE',now(),now())",
                labTest, fix.organization(), labTest.toString());
        jdbc.update(
                "insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,'ORDERED',now(),now(),now())",
                labOrder, fix.organization(), fix.branch(), patient, otherDoctorUser);
        jdbc.update(
                "insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','ORDERED',now(),now())",
                labItem, labOrder, labTest);
        jdbc.update(
                "insert into radiology_procedures(id,organization_id,name,code,status,created_at,updated_at) values(?,?, 'Chest X-Ray', ?,'ACTIVE',now(),now())",
                procedure, fix.organization(), procedure.toString());
        jdbc.update(
                "insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,ordered_by,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'ORDERED',now(),now(),now())",
                radiologyOrder, fix.organization(), fix.branch(), patient, procedure, otherDoctorUser);

        authenticate(fix, Set.of("DOCTOR_CLINICAL_RECORD_VIEW"));
        var myLabs = portal.listDiagnostics(
                0, 7, "PATHOLOGY", "UHID-DIAG-APPOINTMENT-CROSS-DOCTOR", "MY_PATIENTS");
        var allBranchLabs = portal.listDiagnostics(
                0, 7, "PATHOLOGY", "UHID-DIAG-APPOINTMENT-CROSS-DOCTOR", "ALL_BRANCH");
        var myRadiology = portal.listDiagnostics(
                0, 7, "RADIOLOGY", "UHID-DIAG-APPOINTMENT-CROSS-DOCTOR", "MY_PATIENTS");
        var allBranchRadiology = portal.listDiagnostics(
                0, 7, "RADIOLOGY", "UHID-DIAG-APPOINTMENT-CROSS-DOCTOR", "ALL_BRANCH");

        assertThat(myLabs.totalElements()).isZero();
        assertThat(myRadiology.totalElements()).isZero();
        assertThat(allBranchLabs.content()).singleElement().satisfies(item -> {
            assertThat(item.orderId()).isEqualTo(labOrder);
            assertThat(item.orderingDoctorId()).isEqualTo(otherDoctor);
            assertThat(item.crossDoctor()).isTrue();
        });
        assertThat(allBranchRadiology.content()).singleElement().satisfies(item -> {
            assertThat(item.orderId()).isEqualTo(radiologyOrder);
            assertThat(item.orderingDoctorId()).isEqualTo(otherDoctor);
            assertThat(item.crossDoctor()).isTrue();
        });
    }

    private UUID insertDiagnosticPatient(UUID organization, UUID branch, String uhid) {
        UUID patient = UUID.randomUUID();
        jdbc.update(
                "insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,?,'Diagnostic','Patient','ACTIVE',now(),now())",
                patient, organization, branch, uhid);
        return patient;
    }

    private Fixture fixture() {
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID(), otherBranch = UUID.randomUUID();
        UUID user = insertUser(org);
        jdbc.update(
                "insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Hospital', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now())",
                org, org.toString(), org.toString().replace("-", ""), org + "@example.test");
        jdbc.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values (?, ?, 'Branch', ?, 'Asia/Kolkata','ACTIVE',now(),now())",
                branch, org, branch.toString());
        jdbc.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values (?, ?, 'Branch 2', ?, 'Asia/Kolkata','ACTIVE',now(),now())",
                otherBranch, org, otherBranch.toString());
        UUID doctor = insertDoctor(user);
        jdbc.update(
                "insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, org, branch, user);
        UUID doctorRole = UUID.randomUUID();
        jdbc.update(
                "insert into roles(id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) values(?,?,'DOCTOR','Doctor','ORGANIZATION',true,'ACTIVE',now(),now())",
                doctorRole, org);
        jdbc.update(
                "insert into user_roles(id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, doctorRole, org, branch, user);
        return new Fixture(org, branch, otherBranch, user, doctor, "Asia/Kolkata");
    }

    private UUID insertUser(UUID org) {
        UUID user = UUID.randomUUID();
        jdbc.update(
                "insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values (?, ?, 'Doctor','Test',?,'ACTIVE','ACTIVE',now(),now())",
                user, org, user + "@example.test");
        return user;
    }

    private UUID insertDoctor(UUID user) {
        UUID doctor = UUID.randomUUID();
        jdbc.update(
                "insert into doctor_profiles(id,user_id,status,created_at,updated_at) values (?, ?, 'ACTIVE',now(),now())",
                doctor, user);
        return doctor;
    }

    private UUID insertDepartment(UUID org, UUID branch) {
        UUID dept = UUID.randomUUID();
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Department', ?, 'ACTIVE',now(),now())",
                dept, org, branch, dept.toString());
        return dept;
    }

    private UUID insertAppointmentType(UUID org, UUID branch) {
        UUID type = UUID.randomUUID();
        jdbc.update(
                "insert into appointment_types(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Consultation', ?, 'ACTIVE',now(),now())",
                type, org, branch, type.toString());
        return type;
    }

    private DoctorScheduleRequest scheduleRequest(UUID branch, UUID dept, short day, LocalTime start, LocalTime end) {
        return new DoctorScheduleRequest(branch, dept, day, start, end, 30, LocalDate.of(2030, 1, 1), null, "ACTIVE");
    }

    private int countSchedules(UUID doctor) {
        return Objects.requireNonNull(
                jdbc.queryForObject("SELECT count(*) FROM doctor_schedules WHERE doctor_id = ?", Integer.class, doctor),
                "Schedule count must not be null");
    }

    private void authenticate(Fixture fix, Set<String> permissions) {
        var user = new AuthenticatedUser(fix.user(), fix.organization(), fix.branch(), Set.of("DOCTOR"), permissions,
                0L);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private void authenticate(Fixture fix, Set<String> permissions, UUID sessionId) {
        var user = new AuthenticatedUser(fix.user(), fix.organization(), fix.branch(), Set.of("DOCTOR"), permissions,
                0L, com.hms.security.ProductCode.HMS, sessionId, null);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private record Fixture(UUID organization, UUID branch, UUID otherBranch, UUID user, UUID doctor, String timezone) {
    }
}
