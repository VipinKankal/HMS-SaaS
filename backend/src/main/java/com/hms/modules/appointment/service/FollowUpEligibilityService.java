package com.hms.modules.appointment.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

@Service
public class FollowUpEligibilityService {
    public record Eligibility(boolean eligible,String consultationType,String reason,UUID originalConsultationId,
                              LocalDate eligibilityExpiresOn,String feeType) {}
    public record Restriction(UUID patientId,int allowedDays,boolean blocked,String reason) {}
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final com.hms.modules.audit.service.AuditService audit;
    public FollowUpEligibilityService(JdbcTemplate jdbc,AuthorizationService auth,com.hms.modules.audit.service.AuditService audit) { this.jdbc=jdbc; this.auth=auth;this.audit=audit; }
    public static boolean withinWindow(Instant completion,Instant appointment,ZoneId zone,int days) {
        LocalDate original=completion.atZone(zone).toLocalDate(), target=appointment.atZone(zone).toLocalDate();
        return !appointment.isBefore(completion) && !target.isBefore(original) && !target.isAfter(original.plusDays(days));
    }
    @Transactional(readOnly=true)
    public Eligibility evaluate(UUID patient,UUID doctor,Instant appointment) {
        UUID org=auth.requireOrganizationId(), branch=auth.requireBranchId();
        if(patient==null) return no("PATIENT_REQUIRED",null,null);
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from patients where id=? and organization_id=?",Integer.class,patient,org)))
            throw new AuthorizationException("PATIENT_ACCESS_DENIED","Patient not found in this hospital");
        String timezone=jdbc.queryForObject("select timezone from organizations where id=?",String.class,org);
        ZoneId zone=ZoneId.of(timezone==null || timezone.isBlank()?"Asia/Kolkata":timezone);
        var restrictions=jdbc.queryForList("select * from doctor_follow_up_restrictions where organization_id=? and branch_id=? and doctor_id=? and patient_id=?",org,branch,doctor,patient);
        int days=7;
        if(!restrictions.isEmpty()) {
            if(Boolean.TRUE.equals(restrictions.getFirst().get("blocked"))) return no("DOCTOR_RESTRICTION",null,null);
            days=((Number)restrictions.getFirst().get("allowed_days")).intValue();
        }
        // Only real completed original consultations qualify. Follow-ups and amendment copies never restart the clock.
        var originals=jdbc.queryForList("""
            select c.id,c.completed_at from consultations c join opd_visits v on v.id=c.opd_visit_id
            join doctor_profiles d on (c.doctor_id=d.user_id or c.doctor_id=d.id)
            left join appointments a on a.id=v.appointment_id
            left join visit_types t on t.id=v.visit_type_id
            where d.id=? and v.patient_id=? and v.organization_id=? and v.branch_id=?
             and c.status='COMPLETED' and c.completed_at is not null and c.completed_at<=?
             and c.previous_consultation_id is null and v.status not in ('CANCELLED','NO_SHOW')
             and coalesce(a.consultation_fee_type,'NEW')<>'FOLLOW_UP'
             and upper(coalesce(t.code,'')) not in ('FOLLOW_UP','FOLLOWUP','FOLLOW-UP')
            order by c.completed_at desc,c.id desc limit 1
            """,doctor,patient,org,branch,Timestamp.from(Instant.now().isBefore(appointment)?Instant.now():appointment));
        if(originals.isEmpty()) return no("NO_QUALIFYING_COMPLETED_CONSULTATION",null,null);
        var original=originals.getFirst(); UUID id=(UUID)original.get("id");
        Instant completed=((Timestamp)original.get("completed_at")).toInstant();
        LocalDate expires=completed.atZone(zone).toLocalDate().plusDays(days);
        if(!withinWindow(completed,appointment,zone,days)) return no("FOLLOW_UP_WINDOW_EXPIRED",id,expires);
        return new Eligibility(true,"FOLLOW_UP","WITHIN_7_DAYS",id,expires,"FOLLOW_UP");
    }
    private static Eligibility no(String reason,UUID id,LocalDate expires) { return new Eligibility(false,"NEW",reason,id,expires,"NEW"); }
    @Transactional
    public void restrict(Restriction request) {
        auth.requireRole("DOCTOR"); UUID org=auth.requireOrganizationId(),branch=auth.requireBranchId();
        if(request.patientId()==null || request.allowedDays()<0 || request.allowedDays()>7 || request.reason()==null || request.reason().isBlank() || request.reason().length()>500)
            throw new BusinessValidationException("FOLLOW_UP_RESTRICTION_INVALID","Patient, 0–7 days and a reason are required");
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from patients where id=? and organization_id=?",Integer.class,request.patientId(),org)))
            throw new AuthorizationException("PATIENT_ACCESS_DENIED","Patient not found");
        UUID doctor=jdbc.queryForObject("select id from doctor_profiles where user_id=?",UUID.class,auth.currentUserId());
        jdbc.update("""
            insert into doctor_follow_up_restrictions(organization_id,branch_id,doctor_id,patient_id,allowed_days,blocked,reason,updated_by)
            values(?,?,?,?,?,?,?,?) on conflict(organization_id,branch_id,doctor_id,patient_id)
            do update set allowed_days=excluded.allowed_days,blocked=excluded.blocked,reason=excluded.reason,updated_by=excluded.updated_by,updated_at=now()
            """,org,branch,doctor,request.patientId(),request.allowedDays(),request.blocked(),request.reason(),auth.currentUserId());
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("PRICING","PATIENT_FOLLOW_UP_RESTRICTION_UPDATED","Patient",request.patientId())
                .withPatient(request.patientId()).withOrganization(org));
    }
}
