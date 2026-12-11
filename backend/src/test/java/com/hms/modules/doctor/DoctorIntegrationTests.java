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

    private record Fixture(UUID organization, UUID branch, UUID otherBranch, UUID user, UUID doctor, String timezone) {
    }
}
