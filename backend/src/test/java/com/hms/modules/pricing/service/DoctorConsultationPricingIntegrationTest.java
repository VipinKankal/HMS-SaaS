package com.hms.modules.pricing.service;

import com.hms.modules.appointment.service.FollowUpEligibilityService;
import com.hms.testing.PostgresTestDatabase;
import com.hms.security.AuthenticatedUser;
import com.hms.common.exception.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=none","logging.level.root=WARN","debug=false","logging.level.org.springframework=WARN"})
@EnabledIf("databaseAvailable")
class DoctorConsultationPricingIntegrationTest {
    static boolean databaseAvailable() {return PostgresTestDatabase.available();}
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {PostgresTestDatabase.configure(r);}
    @Autowired DoctorConsultationPricing service;
    @Autowired FollowUpEligibilityService eligibility;
    @Autowired DoctorFeeNotifications notifications;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.hms.modules.appointment.service.AppointmentService appointments;
    @Autowired com.hms.modules.patientbilling.service.PatientChargeService charges;
    @Autowired DoctorFeeAnalytics analytics;
    @Autowired DoctorFeeImport imports;
    @Autowired com.hms.modules.patientbilling.service.PatientBillService bills;
    UUID org,branch,user,doctor,patient;
    @BeforeEach void fixture() {
        org=UUID.randomUUID();branch=UUID.randomUUID();user=UUID.randomUUID();doctor=UUID.randomUUID();patient=UUID.randomUUID();
        jdbc.update("insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values(?, 'Hospital', ?, ?, ?,'Asia/Kolkata','INR','ACTIVE',now(),now())",org,org.toString(),org.toString().replace("-",""),org+"@test.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Branch',?,'Asia/Kolkata','ACTIVE',now(),now())",branch,org,branch.toString());
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Doctor','Fee',?,'ACTIVE','ACTIVE',now(),now())",user,org,user+"@test.invalid");
        jdbc.update("insert into doctor_profiles(id,user_id,status,created_at,updated_at) values(?,?,'ACTIVE',now(),now())",doctor,user);
        jdbc.update("insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",UUID.randomUUID(),user,org,branch,user);
        UUID doctorRole=UUID.randomUUID();
        jdbc.update("insert into roles(id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) values(?,?,'DOCTOR','Doctor','ORGANIZATION',true,'ACTIVE',now(),now())",doctorRole,org);
        jdbc.update("insert into user_roles(id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,?,'ACTIVE',now(),?)",UUID.randomUUID(),user,doctorRole,org,branch,user);
        jdbc.update("insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,?,'Patient','Fee','ACTIVE',now(),now())",patient,org,branch,patient.toString());
        authenticate("HOSPITAL_OWNER",org,branch);
    }
    void authenticate(String role,UUID organization,UUID assignedBranch) {
        var principal=new AuthenticatedUser(user,organization,assignedBranch,Set.of(role),Set.of("APPOINTMENT_CREATE","APPOINTMENT_UPDATE","PATIENT_CHARGE_CREATE","PATIENT_BILL_CREATE","PATIENT_BILL_VIEW"),0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));
    }
    @AfterEach void clear() {SecurityContextHolder.clearContext();}
    DoctorConsultationPricing.FeeRow row(UUID scope,String amount,Instant at,UUID base) {
        return new DoctorConsultationPricing.FeeRow(doctor,scope,new BigDecimal(amount),new BigDecimal("300"),at,"Approved fee setup",base);
    }
    DoctorConsultationPricing.FeeRow row(UUID scope,String amount,Instant at,UUID base,int validityDays) {
        return new DoctorConsultationPricing.FeeRow(doctor,scope,new BigDecimal(amount),new BigDecimal("300"),
                at,"Approved fee setup",base,validityDays);
    }
    UUID publish(DoctorConsultationPricing.FeeRow row,String mode) {
        var preview=service.preview(new DoctorConsultationPricing.Batch(mode,List.of(row)));
        assertThat(preview.valid()).as(preview.rows().toString()).isTrue();
        service.publish(preview.operationId());return preview.operationId();
    }
    @Test void resolvesCentralOverrideAndFutureWithoutActivationAndProtectsHistory() {
        Instant now=Instant.now();
        assertThat(service.resolve(org,doctor,branch,now)).isNull();
        publish(row(null,"500",now.minusSeconds(1),null),"INITIAL");
        var central=service.resolve(org,doctor,branch,now);assertThat(central.newFee()).isEqualByComparingTo("500");
        publish(row(branch,"650",now,null),"INITIAL");
        var current=service.resolve(org,doctor,branch,now.plusSeconds(1));assertThat(current.newFee()).isEqualByComparingTo("650");
        publish(row(branch,"700",now.plusSeconds(3600),current.versionId()),"REVISION");
        assertThat(service.resolve(org,doctor,branch,now.plusSeconds(1)).newFee()).isEqualByComparingTo("650");
        assertThat(service.resolve(org,doctor,branch,now.plusSeconds(3601)).newFee()).isEqualByComparingTo("700");
        assertThat(service.resolve(org,doctor,branch,now.plusSeconds(3601)).followUpValidityDays()).isEqualTo(7);
        assertThatThrownBy(()->jdbc.update("update service_price_versions set price=1 where id=?",current.versionId())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(service.resolve(org,doctor,branch,now.plusSeconds(1)).followUpFee()).isEqualByComparingTo("300");
    }
    @Test void resolvesNewAndFollowUpPricesAgainstIndependentEffectiveDates() {
        Instant first=Instant.now().minusSeconds(10);
        publish(row(branch,"500",first,null,15),"INITIAL");
        var base=service.resolve(org,doctor,branch,first.plusSeconds(1));
        Instant newFrom=first.plusSeconds(60),followUpFrom=first.plusSeconds(120);
        var revision=new DoctorConsultationPricing.FeeRow(doctor,branch,new BigDecimal("600"),
                new BigDecimal("350"),newFrom,"Independent effective dates",base.versionId(),20,followUpFrom);
        publish(revision,"REVISION");

        var beforeNew=service.resolve(org,doctor,branch,first.plusSeconds(30));
        var newEffective=service.resolve(org,doctor,branch,first.plusSeconds(90));
        var followUpEffective=service.resolve(org,doctor,branch,first.plusSeconds(130));
        assertThat(beforeNew.newFee()).isEqualByComparingTo("500");
        assertThat(beforeNew.followUpFee()).isEqualByComparingTo("300");
        assertThat(newEffective.newFee()).isEqualByComparingTo("600");
        assertThat(newEffective.followUpFee()).isEqualByComparingTo("300");
        assertThat(followUpEffective.followUpFee()).isEqualByComparingTo("350");
        assertThat(newEffective.newVersionId()).isNotEqualTo(newEffective.followUpVersionId());
        assertThat(followUpEffective.followUpValidityDays()).isEqualTo(20);
    }
    @Test void draftsRemainResumableAndPublishOnlyWhenExplicitlyRequested() {
        var first=row(branch,"500",Instant.now().plusSeconds(600),null);
        var saved=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(first)));
        assertThat(saved.valid()).isTrue();
        jdbc.update("update doctor_fee_operations set created_at=now()-interval '31 minutes' where id=?",
                saved.operationId());

        assertThat(service.drafts())
                .extracting(draft -> draft.operationId())
                .contains(saved.operationId());
        var resumed=service.draft(saved.operationId());
        assertThat(resumed.rows()).hasSize(1);
        assertThat(resumed.rows().getFirst().newFee()).isEqualByComparingTo("500");

        var revised=service.updateDraft(saved.operationId(),new DoctorConsultationPricing.Batch("INITIAL",
                List.of(row(branch,"650",Instant.now().plusSeconds(900),null))));
        assertThat(revised.valid()).isTrue();
        assertThat(revised.operationId()).isEqualTo(saved.operationId());
        assertThat(service.draft(saved.operationId()).rows().getFirst().newFee())
                .isEqualByComparingTo("650");
        assertThat(service.resolve(org,doctor,branch,Instant.now())).isNull();

        service.publish(saved.operationId());
        assertThat(service.drafts()).isEmpty();
        assertThat(service.resolve(org,doctor,branch,Instant.now().plusSeconds(901)).newFee())
                .isEqualByComparingTo("650");
    }

    @Test void effectiveToExpiresOnlyItsConsultationTypeAndDatabaseRejectsOverlaps() {
        Instant start=Instant.now().minusSeconds(300);
        Instant end=Instant.now().plusSeconds(600);
        var initial=new DoctorConsultationPricing.FeeRow(doctor,branch,new BigDecimal("500"),
                new BigDecimal("300"),start,"Bounded New fee",null,15,start,end,null);
        UUID operation=publish(initial,"INITIAL");
        var now=service.resolve(org,doctor,branch,Instant.now());
        assertThat(now.newFee()).isEqualByComparingTo("500");
        assertThat(now.followUpFee()).isEqualByComparingTo("300");
        var expired=service.resolve(org,doctor,branch,end.plusSeconds(1));
        assertThat(expired.newFee()).isNull();
        assertThat(expired.followUpFee()).isEqualByComparingTo("300");

        UUID version=jdbc.queryForObject("select id from service_price_versions where operation_id=?",
                UUID.class,operation);
        assertThatThrownBy(()->jdbc.update("""
                insert into doctor_fee_effective_periods(id,organization_id,branch_id,branch_scope_id,
                    doctor_id,price_version_id,consultation_type,effective_from,effective_to,status,created_by)
                values(?,?,?,?,?,?,'NEW',?,?, 'PUBLISHED',?)
                """,UUID.randomUUID(),org,branch,branch,doctor,version,Timestamp.from(start.plusSeconds(1)),
                Timestamp.from(end),user)).isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test void deactivatingFuturePriceRestoresThePreviousOpenEndedPrice() {
        Instant now=Instant.now();
        UUID original=publish(row(branch,"500",now.minusSeconds(600),null),"INITIAL");
        UUID originalVersion=jdbc.queryForObject(
                "select id from service_price_versions where operation_id=?",UUID.class,original);
        var current=service.resolve(org,doctor,branch,now);
        Instant future=now.plusSeconds(3600);
        UUID scheduled=publish(new DoctorConsultationPricing.FeeRow(doctor,branch,new BigDecimal("700"),
                new BigDecimal("400"),future,"Future revision",current.versionId()),"REVISION");
        UUID scheduledVersion=jdbc.queryForObject(
                "select id from service_price_versions where operation_id=?",UUID.class,scheduled);
        assertThat(service.resolve(org,doctor,branch,future.plusSeconds(1)).newFee()).isEqualByComparingTo("700");

        service.deactivate(scheduledVersion,"NEW");

        var restored=service.resolve(org,doctor,branch,future.plusSeconds(1));
        assertThat(restored.newFee()).isEqualByComparingTo("500");
        assertThat(restored.newVersionId()).isEqualTo(originalVersion);
        assertThat(jdbc.queryForObject(
                "select status from doctor_fee_effective_periods where price_version_id=? and consultation_type='NEW'",
                String.class,scheduledVersion)).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("select count(*) from service_price_versions where organization_id=?",
                Integer.class,org)).isEqualTo(2);
    }
    @Test void rejectsInvalidBulkAndStalePreviewAndSafelyRetriesPublication() {
        var invalid=new DoctorConsultationPricing.FeeRow(doctor,branch,null,BigDecimal.ZERO,Instant.now(),"reason",null);
        var rejected=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(null,"500",Instant.now(),null),invalid)));
        assertThat(rejected.valid()).isFalse();assertThat(rejected.operationId()).isNull();
        assertThat(service.resolve(org,doctor,branch,Instant.now())).isNull();
        var first=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"500",Instant.now(),null))));
        var stale=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"600",Instant.now().plusSeconds(1),null))));
        service.publish(first.operationId());
        Integer count=jdbc.queryForObject("select count(*) from notifications where organization_id=?",Integer.class,org);
        service.publish(first.operationId());
        assertThat(jdbc.queryForObject("select count(*) from notifications where organization_id=?",Integer.class,org)).isEqualTo(count);
        assertThatThrownBy(()->service.publish(stale.operationId())).isInstanceOf(BusinessValidationException.class);
        assertThat(jdbc.queryForObject("select count(*) from service_price_versions where organization_id=?",Integer.class,org)).isEqualTo(1);
    }
    @Test void enforcesRoleHospitalAndBranchIsolation() {
        authenticate("HOSPITAL_ADMIN",org,branch);
        assertThatThrownBy(()->service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"500",Instant.now(),null))))).isInstanceOf(AuthorizationException.class);
        authenticate("HOSPITAL_OWNER",UUID.randomUUID(),branch);
        var foreign=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"500",Instant.now(),null))));assertThat(foreign.valid()).isFalse();
        authenticate("HOSPITAL_OWNER",org,branch);
        var unassigned=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(UUID.randomUUID(),"500",Instant.now(),null))));assertThat(unassigned.valid()).isFalse();
    }
    UUID consultation(Instant completed,String status,UUID appointment) {
        UUID visit=UUID.randomUUID(),consultation=UUID.randomUUID();
        jdbc.update("insert into opd_visits(id,organization_id,branch_id,patient_id,doctor_id,appointment_id,status,completed_at) values(?,?,?,?,?,?,'COMPLETED',?)",visit,org,branch,patient,user,appointment,Timestamp.from(completed));
        jdbc.update("insert into consultations(id,opd_visit_id,doctor_id,status,completed_at) values(?,?,?,?,?)",consultation,visit,user,status,Timestamp.from(completed));return consultation;
    }
    @Test void latestCompletedConsultationUsesItsSavedInclusiveValidityWindow() {
        Instant completed=Instant.now().minusSeconds(6*86400);UUID original=consultation(completed,"COMPLETED",null);
        var result=eligibility.evaluate(patient,doctor,Instant.now());assertThat(result.eligible()).isTrue();assertThat(result.originalConsultationId()).isEqualTo(original);
        UUID appointment=UUID.randomUUID();
        jdbc.update("insert into appointments(id,organization_id,branch_id,patient_id,doctor_id,consultation_fee_type,follow_up_original_consultation_id,status) values(?,?,?,?,?,'FOLLOW_UP',?,'COMPLETED')",appointment,org,branch,patient,doctor,original);
        UUID latest=consultation(Instant.now().minusSeconds(60),"COMPLETED",appointment);
        assertThat(eligibility.evaluate(patient,doctor,Instant.now()).originalConsultationId()).isEqualTo(latest);
        assertThat(eligibility.evaluate(patient,doctor,Instant.now().plusSeconds(8*86400)).eligible()).isFalse();
        assertThat(eligibility.evaluate(patient,UUID.randomUUID(),Instant.now()).eligible()).isFalse();
        assertThatThrownBy(()->eligibility.evaluate(UUID.randomUUID(),doctor,Instant.now())).isInstanceOf(AuthorizationException.class);
        authenticate("RECEPTIONIST",org,UUID.randomUUID());assertThat(eligibility.evaluate(patient,doctor,Instant.now()).eligible()).isFalse();
    }
    @Test void incompleteCancelledAndDraftConsultationsCannotQualify() {
        consultation(Instant.now().minusSeconds(60),"DRAFT",null);consultation(Instant.now().minusSeconds(50),"CANCELLED",null);
        assertThat(eligibility.evaluate(patient,doctor,Instant.now()).eligible()).isFalse();
        authenticate("RECEPTIONIST",org,branch);
        assertThatThrownBy(()->eligibility.restrict(new FollowUpEligibilityService.Restriction(patient,7,false,"override"))).isInstanceOf(AuthorizationException.class);
    }
    com.hms.modules.appointment.dto.request.AppointmentRequest booking() {
        UUID department=UUID.randomUUID(),type=UUID.randomUUID();
        jdbc.update("insert into departments(id,organization_id,branch_id,name,code,status,created_at,updated_at) values(?,?,?,'Fee department',?,'ACTIVE',now(),now())",department,org,branch,department.toString());
        jdbc.update("insert into user_departments(id,user_id,department_id,status,assigned_at) values(?,?,?,'ACTIVE',now())",UUID.randomUUID(),user,department);
        jdbc.update("insert into appointment_types(id,organization_id,branch_id,name,code,status) values(?,?,?,'Consultation',?,'ACTIVE')",type,org,branch,type.toString());
        var day=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
        jdbc.update("insert into doctor_schedules(id,doctor_id,branch_id,department_id,day_of_week,start_time,end_time,status) values(?,?,?,?,?,'09:00','17:00','ACTIVE')",UUID.randomUUID(),doctor,branch,department,day.getDayOfWeek().getValue());
        Instant at=day.atTime(10,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        return new com.hms.modules.appointment.dto.request.AppointmentRequest(
                patient, doctor, department, type, at, at.plusSeconds(1800), null, null, "Hospital Visit",
                null, null, null);
    }
    @Test void bookingRequiresFeesAndBillingPreservesSnapshotAcrossRevisionsAndRetries() {
        var request=booking();
        assertThatThrownBy(()->appointments.create(request)).isInstanceOf(ResourceNotFoundException.class);
        publish(row(branch,"500",Instant.now().minusSeconds(1),null),"INITIAL");
        UUID original=consultation(Instant.now().minusSeconds(86400),"COMPLETED",null);
        var applicable=service.resolve(org,doctor,branch,request.scheduledStartAt());
        var booked=appointments.create(request);
        var snapshot=jdbc.queryForMap("select * from appointments where id=?",booked.id());
        assertThat(snapshot.get("consultation_fee_snapshot")).isEqualTo(new BigDecimal("300.0000"));
        assertThat(snapshot.get("consultation_currency")).isEqualTo("INR");
        assertThat(snapshot.get("consultation_fee_type")).isEqualTo("FOLLOW_UP");
        assertThat(snapshot.get("consultation_fee_version_id")).isEqualTo(applicable.followUpVersionId());
        assertThat(snapshot.get("follow_up_validity_days_snapshot")).isEqualTo(7);
        assertThat(snapshot.get("follow_up_original_consultation_id")).isEqualTo(original);
        var current=service.resolve(org,doctor,branch,Instant.now());
        publish(new DoctorConsultationPricing.FeeRow(doctor,branch,new BigDecimal("650"),new BigDecimal("350"),Instant.now(),"Revision",current.versionId()),"REVISION");
        var afterRevision=jdbc.queryForMap("select * from appointments where id=?",booked.id());
        assertThat(afterRevision.get("consultation_fee_snapshot")).isEqualTo(snapshot.get("consultation_fee_snapshot"));
        assertThat(afterRevision.get("consultation_currency")).isEqualTo(snapshot.get("consultation_currency"));
        assertThat(afterRevision.get("consultation_fee_type")).isEqualTo(snapshot.get("consultation_fee_type"));
        assertThat(afterRevision.get("consultation_fee_version_id")).isEqualTo(snapshot.get("consultation_fee_version_id"));
        assertThat(afterRevision.get("follow_up_validity_days_snapshot"))
                .isEqualTo(snapshot.get("follow_up_validity_days_snapshot"));
        UUID visit=UUID.randomUUID(),billable=UUID.randomUUID();
        jdbc.update("insert into opd_visits(id,organization_id,branch_id,patient_id,doctor_id,appointment_id,status,check_in_at) values(?,?,?,?,?,?,'REGISTERED',now())",visit,org,branch,patient,user,booked.id());
        jdbc.update("insert into service_masters(id,organization_id,branch_id,name,code,service_type,default_price,status) values(?,?,?,'Consultation',?,'CONSULTATION',999,'ACTIVE')",billable,org,branch,billable.toString());
        var chargeRequest=new com.hms.modules.patientbilling.dto.request.PatientChargeRequest(patient,billable,visit,null,BigDecimal.ONE);
        var charge=charges.create(chargeRequest);
        assertThat(charge.unitPrice()).isEqualByComparingTo("300");
        assertThat(charges.create(chargeRequest).id()).isEqualTo(charge.id());
        var bill=bills.create(new com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest(patient,List.of(charge.id()),visit,null,null,null,null,null,null));
        bills.issue(bill.id());
        assertThat(bills.get(bill.id()).items().getFirst().unitPrice()).isEqualByComparingTo("300");
        assertThat(jdbc.queryForObject("select consultation_fee_snapshot from appointments where id=?",BigDecimal.class,booked.id())).isEqualByComparingTo("300");
        @SuppressWarnings("unchecked") var summary=(Map<String,Object>)analytics.read(branch,doctor,null,null,null,null).get("summary");
        assertThat((BigDecimal)summary.get("billed")).isEqualByComparingTo("300");
        @SuppressWarnings("unchecked") var compared=(Map<String,Object>)analytics.read(branch,doctor,current.versionId(),null,Instant.now().minusSeconds(2*86400),Instant.now().plusSeconds(86400)).get("comparison");
        assertThat(compared).containsEntry("versionId",current.versionId()).containsEntry("mode","SAME_SCOPE_BEFORE_AFTER");
    }
    @Test void newConsultationBookingPersistsFeeVersionCurrencyAndTypeAcrossRevision() {
        var request=booking();
        publish(row(branch,"500",Instant.now().minusSeconds(1),null),"INITIAL");
        var applicable=service.resolve(org,doctor,branch,request.scheduledStartAt());

        var booked=appointments.create(request);
        var snapshot=jdbc.queryForMap("select * from appointments where id=?",booked.id());
        assertThat(snapshot.get("consultation_fee_snapshot")).isEqualTo(new BigDecimal("500.0000"));
        assertThat(snapshot.get("consultation_currency")).isEqualTo("INR");
        assertThat(snapshot.get("consultation_fee_type")).isEqualTo("NEW");
        assertThat(snapshot.get("consultation_fee_version_id")).isEqualTo(applicable.newVersionId());

        publish(new DoctorConsultationPricing.FeeRow(doctor,branch,new BigDecimal("650"),new BigDecimal("350"),
                Instant.now(),"New consultation revision",applicable.versionId()),"REVISION");
        var afterRevision=jdbc.queryForMap("select * from appointments where id=?",booked.id());
        assertThat(afterRevision.get("consultation_fee_snapshot")).isEqualTo(snapshot.get("consultation_fee_snapshot"));
        assertThat(afterRevision.get("consultation_currency")).isEqualTo(snapshot.get("consultation_currency"));
        assertThat(afterRevision.get("consultation_fee_type")).isEqualTo(snapshot.get("consultation_fee_type"));
        assertThat(afterRevision.get("consultation_fee_version_id"))
                .isEqualTo(snapshot.get("consultation_fee_version_id"));
    }

    @Test void selectedConsultationTypeDeterminesTheDisplayedFee() {
        UUID newType = UUID.randomUUID(), followUpType = UUID.randomUUID();
        jdbc.update("insert into appointment_types(id,organization_id,branch_id,name,code,status) values(?,?,?,'New consultation','NEW','ACTIVE')",
                newType, org, branch);
        jdbc.update("insert into appointment_types(id,organization_id,branch_id,name,code,status) values(?,?,?,'Follow-up consultation','FOLLOW_UP','ACTIVE')",
                followUpType, org, branch);
        publish(row(branch, "500", Instant.now().minusSeconds(1), null), "INITIAL");
        Instant appointmentAt = Instant.now().plusSeconds(600);

        var newFee = appointments.consultationFee(doctor, newType, patient, appointmentAt);
        assertThat(newFee.consultationType()).isEqualTo("NEW");
        assertThat(newFee.fee()).isEqualByComparingTo("500");

        assertThatThrownBy(() -> appointments.consultationFee(doctor, followUpType, patient, appointmentAt))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("not eligible for a follow-up");

        consultation(appointmentAt.minusSeconds(86400), "COMPLETED", null);
        var followUpFee = appointments.consultationFee(doctor, followUpType, patient, appointmentAt);
        assertThat(followUpFee.consultationType()).isEqualTo("FOLLOW_UP");
        assertThat(followUpFee.fee()).isEqualByComparingTo("300");

        var explicitlyNewFee = appointments.consultationFee(doctor, newType, patient, appointmentAt);
        assertThat(explicitlyNewFee.consultationType()).isEqualTo("NEW");
        assertThat(explicitlyNewFee.fee()).isEqualByComparingTo("500");
    }

    @Test void concurrentInitialPublicationsCannotCreateDuplicateVersions() throws Exception {
        var one=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"500",Instant.now(),null))));
        var two=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"600",Instant.now().plusSeconds(1),null))));
        try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var tasks=List.of(one,two).stream().map(p->pool.submit(()->{
                authenticate("HOSPITAL_OWNER",org,branch);
                try {service.publish(p.operationId());return true;} catch(BusinessValidationException ex) {return false;}
                finally {SecurityContextHolder.clearContext();}
            })).toList();
            int successes=0;for(var task:tasks) if(task.get(30,java.util.concurrent.TimeUnit.SECONDS)) successes++;
            assertThat(successes).isEqualTo(1);
            assertThat(jdbc.queryForObject("select count(*) from service_price_versions where organization_id=?",Integer.class,org)).isEqualTo(1);
        }
    }
    @Test void importsValidateEveryRowBeforePublicationAndRevisionsPreserveUntouchedFee() throws Exception {
        String csv=imports.template()+doctor+",BRANCH_OVERRIDE,"+branch+",500,300,15,"+Instant.now()+","+Instant.now()+",Initial import,\r\n";
        var preview=imports.validate(new org.springframework.mock.web.MockMultipartFile("file","fees.csv","text/csv",csv.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertThat(preview.valid()).isTrue();assertThat(service.resolve(org,doctor,branch,Instant.now())).isNull();
        service.publish(preview.operationId());var base=service.resolve(org,doctor,branch,Instant.now());
        assertThat(base.followUpValidityDays()).isEqualTo(15);
        var revision=service.revision(new DoctorConsultationPricing.Revision(List.of(base.versionId()),"PERCENT_INCREASE",new BigDecimal("10"),"NEW",Instant.now().plusSeconds(1),"Increase consultation only"));
        assertThat(revision.rows().getFirst().change().newFee()).isEqualByComparingTo("550");
        assertThat(revision.rows().getFirst().change().followUpFee()).isEqualByComparingTo("300");
        String duplicate=csv+doctor+",BRANCH_OVERRIDE,"+branch+",600,350,"+Instant.now()+",Duplicate,\r\n";
        var invalid=imports.validate(new org.springframework.mock.web.MockMultipartFile("file","fees.csv","text/csv",duplicate.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertThat(invalid.valid()).isFalse();assertThat(invalid.operationId()).isNull();
        assertThat(imports.export(doctor,branch,"CURRENT",null,null,null)).contains("500.0000");
    }
    @Test void bulkNotificationsArePersonalConsolidatedAndActivationIsIdempotent() throws Exception {
        UUID secondUser=UUID.randomUUID(),secondDoctor=UUID.randomUUID(),receptionist=UUID.randomUUID();
        for(UUID account:List.of(secondUser,receptionist)) jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Staff','Fee',?,'ACTIVE','ACTIVE',now(),now())",account,org,account+"@test.invalid");
        jdbc.update("insert into doctor_profiles(id,user_id,status) values(?,?,'ACTIVE')",secondDoctor,secondUser);
        for(UUID account:List.of(secondUser,receptionist)) jdbc.update("insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",UUID.randomUUID(),account,org,branch,user);
        UUID role=UUID.randomUUID();
        jdbc.update("insert into roles(id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) values(?,?,'RECEPTIONIST','Receptionist','BRANCH',false,'ACTIVE',now(),now())",role,org);
        jdbc.update("insert into user_roles(id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,?,'ACTIVE',now(),?)",UUID.randomUUID(),receptionist,role,org,branch,user);
        Instant at=Instant.now().plusSeconds(2);
        var second=new DoctorConsultationPricing.FeeRow(secondDoctor,branch,new BigDecimal("800"),new BigDecimal("400"),at,"Bulk setup",null);
        var preview=service.preview(new DoctorConsultationPricing.Batch("INITIAL",List.of(row(branch,"500",at,null),second)));
        service.publish(preview.operationId());
        assertThat(jdbc.queryForObject("select count(*) from notifications where organization_id=? and user_id=? and title='Doctor Consultation Fee Changes'",Integer.class,org,receptionist)).isEqualTo(1);
        String doctorBody=jdbc.queryForObject("select body from notifications where organization_id=? and user_id=? and title='Consultation Fees Updated'",String.class,org,user);
        assertThat(doctorBody).contains("500","Scheduled").doesNotContain("800");
        Thread.sleep(2100);
        int receptionCount=1;
        for(int i=0;i<20 && receptionCount<2;i++) {
            notifications.reconcile();
            receptionCount=jdbc.queryForObject(
                    "select count(*) from notifications where organization_id=? and user_id=? and title='Doctor Consultation Fee Changes'",
                    Integer.class,org,receptionist);
            if(receptionCount<2) Thread.sleep(100);
        }
        int after=jdbc.queryForObject("select count(*) from notifications where organization_id=?",Integer.class,org);
        notifications.reconcile();service.publish(preview.operationId());
        assertThat(jdbc.queryForObject("select count(*) from notifications where organization_id=?",Integer.class,org)).isEqualTo(after);
        assertThat(receptionCount).isEqualTo(2);
    }
}

