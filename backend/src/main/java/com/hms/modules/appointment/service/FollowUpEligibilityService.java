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
    private static final ZoneId HOSPITAL_ZONE = ZoneId.of("Asia/Kolkata");

    public record Eligibility(boolean eligible,String consultationType,String reason,UUID originalConsultationId,
                              LocalDate eligibilityExpiresOn,String feeType) {}
    public record Restriction(UUID patientId,int allowedDays,boolean blocked,String reason) {}
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final com.hms.modules.audit.service.AuditService audit;
    public FollowUpEligibilityService(JdbcTemplate jdbc,AuthorizationService auth,com.hms.modules.audit.service.AuditService audit) { this.jdbc=jdbc; this.auth=auth;this.audit=audit; }
    public static boolean withinWindow(Instant completion,Instant appointment,ZoneId zone,int days) {
        LocalDate original=completion.atZone(zone).toLocalDate(), target=appointment.atZone(zone).toLocalDate();
        return !target.isBefore(original) && !target.isAfter(original.plusDays(days));
    }
    @Transactional(readOnly=true)
    public Eligibility evaluate(UUID patient,UUID doctor,Instant appointment) {
        UUID org=auth.requireOrganizationId(), branch=auth.requireBranchId();
        if(patient==null) return no("PATIENT_REQUIRED",null,null);
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from patients where id=? and organization_id=?",Integer.class,patient,org)))
            throw new AuthorizationException("PATIENT_ACCESS_DENIED","Patient not found in this hospital");
        LocalDate appointmentDate=(appointment==null?Instant.now():appointment).atZone(HOSPITAL_ZONE).toLocalDate();
        var restrictions=jdbc.queryForList("select * from doctor_follow_up_restrictions where organization_id=? and branch_id=? and doctor_id=? and patient_id=?",org,branch,doctor,patient);
        boolean blocked=!restrictions.isEmpty() && Boolean.TRUE.equals(restrictions.getFirst().get("blocked"));
        Integer restrictionDays=restrictions.isEmpty()?null:((Number)restrictions.getFirst().get("allowed_days")).intValue();
        String scopeQuery="""
            select c.id,c.completed_at,c.applied_follow_up_validity_days,c.follow_up_eligible_until
            from consultations c join opd_visits v on v.id=c.opd_visit_id
            join doctor_profiles d on (c.doctor_id=d.user_id or c.doctor_id=d.id)
            left join appointments a on a.id=v.appointment_id
            where d.id=? and v.patient_id=? and v.organization_id=? and v.branch_id=?
             and c.status='COMPLETED' and c.completed_at is not null
             and (c.completed_at at time zone 'Asia/Kolkata')::date<=?
             and v.status not in ('CANCELLED','NO_SHOW')
             and (a.id is null or a.status not in ('CANCELLED','NO_SHOW'))
            """;
        var completed=jdbc.queryForList(scopeQuery+" order by c.completed_at desc,c.id desc limit 1",
                doctor,patient,org,branch,java.sql.Date.valueOf(appointmentDate));
        if(completed.isEmpty()) return no("NO_QUALIFYING_COMPLETED_CONSULTATION",null,null);

        if(!blocked) {
            var eligible=jdbc.queryForList(scopeQuery+"""
                and ((c.completed_at at time zone 'Asia/Kolkata')::date
                     + least(coalesce(c.applied_follow_up_validity_days,7),coalesce(?,3650)))>=?
                order by c.completed_at desc,c.id desc limit 1
                """,doctor,patient,org,branch,java.sql.Date.valueOf(appointmentDate),
                    restrictionDays,java.sql.Date.valueOf(appointmentDate));
            if(!eligible.isEmpty()) {
                var match=eligible.getFirst();
                LocalDate completedDate=((Timestamp)match.get("completed_at")).toInstant().atZone(HOSPITAL_ZONE).toLocalDate();
                int configuredDays=match.get("applied_follow_up_validity_days")==null
                        ?7:((Number)match.get("applied_follow_up_validity_days")).intValue();
                int days=restrictionDays==null?configuredDays:Math.min(configuredDays,restrictionDays);
                return new Eligibility(true,"FOLLOW_UP","WITHIN_CONFIGURED_VALIDITY",
                        (UUID)match.get("id"),completedDate.plusDays(days),"FOLLOW_UP");
            }
        }
        Map<String,Object> latest=completed.getFirst();
        LocalDate completedDate=((Timestamp)latest.get("completed_at")).toInstant().atZone(HOSPITAL_ZONE).toLocalDate();
        int configuredDays=latest.get("applied_follow_up_validity_days")==null
                ?7:((Number)latest.get("applied_follow_up_validity_days")).intValue();
        int days=restrictionDays==null?configuredDays:Math.min(configuredDays,restrictionDays);
        LocalDate expires=completedDate.plusDays(days);
        return no(blocked?"DOCTOR_RESTRICTION":"FOLLOW_UP_WINDOW_EXPIRED",(UUID)latest.get("id"),expires);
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
