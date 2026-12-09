package com.hms.modules.appointment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.service.AppointmentService;
import com.hms.security.AuthenticatedUser;
import com.hms.testing.PostgresTestDatabase;

@SpringBootTest(properties = { "spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN" })
@EnabledIf("databaseAvailable")
class AppointmentConcurrencyIntegrationTests {
    static boolean databaseAvailable() {
        return PostgresTestDatabase.available();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry p) {
        PostgresTestDatabase.configure(p);
    }

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    AppointmentService service;

    @Test
    void concurrentFirstBookingsProduceOneAppointmentAndOneConflict() throws Exception {
        Fixture f = fixture();
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int i = 0; i < 2; i++)
                attempts.add(pool.submit(() -> {
                    authenticate(f);
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        service.create(f.request());
                        return true;
                    } catch (com.hms.common.exception.ConflictException expected) {
                        return false;
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int successes = 0;
            for (var result : attempts)
                if (result.get(30, TimeUnit.SECONDS))
                    successes++;
            assertThat(successes).isEqualTo(1);
            assertThat(jdbc.queryForObject("select count(*) from appointments where doctor_id=?", Integer.class,
                    f.doctor())).isEqualTo(1);
        }
    }

    @Test
    void bookingHonorsBranchTimezoneAndHoliday() {
        Fixture f = fixture();
        jdbc.update(
                "insert into holidays(id,organization_id,branch_id,holiday_date,name,status) values (?, ?, ?, ?, 'Closed','ACTIVE')",
                UUID.randomUUID(), f.organization(), f.branch(),
                java.sql.Date.valueOf(f.request().scheduledStartAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()));
        authenticate(f);
        try {
            assertThatThrownBy(() -> service.create(f.request()))
                    .isInstanceOf(com.hms.common.exception.ConflictException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(Fixture f) {
        var user = new AuthenticatedUser(f.user(), f.organization(), f.branch(), Set.of("RECEPTIONIST"),
                Set.of("APPOINTMENT_CREATE"), 0L);
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private Fixture fixture() {
        UUID org = UUID.randomUUID(), branch = UUID.randomUUID(), user = UUID.randomUUID(), doctor = UUID.randomUUID(),
                patient = UUID.randomUUID(), dept = UUID.randomUUID(), type = UUID.randomUUID();
        jdbc.update(
                "insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Hospital', ?, ?, ?, 'UTC','INR','ACTIVE',now(),now())",
                org, org.toString(), org.toString().replace("-", ""), org + "@example.test");
        jdbc.update(
                "insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values (?, ?, 'Branch', ?, 'Asia/Kolkata','ACTIVE',now(),now())",
                branch, org, branch.toString());
        jdbc.update(
                "insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values (?, ?, 'Doctor','Test',?,'ACTIVE','ACTIVE',now(),now())",
                user, org, user + "@example.test");
        jdbc.update(
                "insert into doctor_profiles(id,user_id,status,created_at,updated_at) values (?, ?, 'ACTIVE',now(),now())",
                doctor, user);
        jdbc.update(
                "insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",
                UUID.randomUUID(), user, org, branch, user);
        UUID priceVersion = UUID.randomUUID();
        jdbc.update(
                "insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,previous_price,follow_up_price,currency_code,effective_from,status,version_number,change_reason,created_by,created_at,updated_at,follow_up_validity_days,new_effective_from,follow_up_effective_from) values(?,?,?,'DOCTOR_FEE',?,500,300,250,'INR',now(),'PUBLISHED',1,'Concurrency fixture',?,now(),now(),7,now(),now())",
                priceVersion, org, branch, doctor, user);
        for (String consultationType : List.of("NEW", "FOLLOW_UP")) {
            jdbc.update("""
                    insert into doctor_fee_effective_periods(id,organization_id,branch_id,branch_scope_id,
                        doctor_id,price_version_id,consultation_type,effective_from,status,created_by)
                    values(?,?,?,?,?,?,?,now(),'PUBLISHED',?)
                    """, UUID.randomUUID(), org, branch, branch, doctor, priceVersion, consultationType, user);
        }
        jdbc.update(
                "insert into patients(id,organization_id,uhid,first_name,last_name,status,created_at,updated_at) values (?, ?, ?, 'Patient','Test','ACTIVE',now(),now())",
                patient, org, patient.toString());
        jdbc.update(
                "insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Department', ?, 'ACTIVE',now(),now())",
                dept, org, branch, dept.toString());
        jdbc.update(
                "insert into appointment_types(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?, ?, ?, 'Consultation', ?, 'ACTIVE',now(),now())",
                type, org, branch, type.toString());
        LocalDate day = LocalDate.of(2030, 1, 7);
        jdbc.update(
                "insert into doctor_schedules(id,doctor_id,branch_id,department_id,day_of_week,start_time,end_time,status,created_at,updated_at) values (?, ?, ?, ?, ?, '09:00','17:00','ACTIVE',now(),now())",
                UUID.randomUUID(), doctor, branch, dept, day.getDayOfWeek().getValue());
        Instant start = day.atTime(10, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        return new Fixture(org, branch, user, doctor,
                new AppointmentRequest(patient, doctor, dept, type, start, start.plusSeconds(1800), null, null));
    }

    record Fixture(UUID organization, UUID branch, UUID user, UUID doctor, AppointmentRequest request) {
    }
}
