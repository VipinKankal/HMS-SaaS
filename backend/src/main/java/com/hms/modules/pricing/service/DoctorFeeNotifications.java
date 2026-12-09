package com.hms.modules.pricing.service;

import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.service.NotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Uses the existing durable notifications queue and its retry, read and clear semantics. */
@Service
public class DoctorFeeNotifications {
    private final JdbcTemplate jdbc;
    private final NotificationService notifications;
    private final com.hms.modules.audit.service.AuditService audit;
    public DoctorFeeNotifications(JdbcTemplate jdbc,NotificationService notifications,com.hms.modules.audit.service.AuditService audit) {
        this.jdbc=jdbc; this.notifications=notifications;this.audit=audit;
    }
    private boolean claim(String key) {
        return jdbc.update("insert into doctor_fee_notification_events(event_key) values(?) on conflict do nothing",key)==1;
    }
    private void send(UUID org,UUID branch,UUID user,String key,String title,String body) {
        if(!claim(key+":"+user)) return;
        UUID notification=notifications.enqueue(new NotificationEvent(org,branch,user,null,"DOCTOR_FEE_CHANGED","IN_APP",null,
                null,Map.of(),title,body,null));
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("NOTIFICATIONS","DOCTOR_FEE_NOTIFICATION_ENQUEUED","Notification",notification)
                .withOrganization(org).withSnapshot(null,Map.of("eventKey",key,"recipientUserId",user,"channel","IN_APP")));
    }
    @Transactional
    public void published(UUID org,UUID operation,List<DoctorConsultationPricing.FeeRow> rows) {
        announce(org,operation,rows,false);
    }
    private void announce(UUID org,UUID operation,List<DoctorConsultationPricing.FeeRow> rows,boolean activation) {
        Map<String,List<UUID>> groups=new LinkedHashMap<>();
        for(var row:rows) {
            String state=activation?"Active":row.effectiveFrom().isAfter(Instant.now())
                    || row.followUpEffectiveFrom().isAfter(Instant.now())?"Scheduled":"Active";
            String key="fee:"+operation+":"+row.doctorId()+":"+row.branchId()+":"+(activation?"activation":"publication");
            UUID user=jdbc.queryForObject("select user_id from doctor_profiles where id=?",UUID.class,row.doctorId());
            String previous=row.baseVersionId()==null?"Not configured":jdbc.queryForObject(
                    "select concat('New: INR ',price,', follow-up: INR ',follow_up_price,', validity: ',follow_up_validity_days,' days') from service_price_versions where id=?",
                    String.class,row.baseVersionId());
            // Personal notifications are hospital-scoped so a doctor sees their own central and branch changes.
            send(org,null,user,key,"Consultation Fees Updated", "New Consultation: INR "+row.newFee()+
                    "\nFollow-up: INR "+row.followUpFee()+"\nFollow-up validity: "+row.followUpValidityDays()+" calendar days"+
                    "\nPrevious: "+previous+
                    "\nNew Effective From: "+row.effectiveFrom()+"\nFollow-up Effective From: "+row.followUpEffectiveFrom()+
                    "\nScope: "+(row.branchId()==null?"Central":row.branchId())+"\nStatus: "+state);
            var branches=jdbc.query("""
                select ub.branch_id from user_branches ub join doctor_profiles d on d.user_id=ub.user_id
                where d.id=? and ub.organization_id=? and ub.status='ACTIVE'
                and (?::uuid is null or ub.branch_id=?)
                and (?::uuid is not null or not exists(select 1 from service_price_versions override
                  where override.organization_id=ub.organization_id and override.service_id=d.id
                  and override.branch_id=ub.branch_id and override.follow_up_price is not null
                  and override.effective_from<=?))
                """,(rs,n)->rs.getObject(1,UUID.class),row.doctorId(),org,row.branchId(),row.branchId(),row.branchId(),Timestamp.from(row.effectiveFrom()));
            for(UUID branch:branches) groups.computeIfAbsent(branch+"|"+row.effectiveFrom()+"|"+state,x->new ArrayList<>()).add(row.doctorId());
        }
        for(var group:groups.entrySet()) {
            String[] parts=group.getKey().split("\\|"); UUID branch=UUID.fromString(parts[0]);
            var recipients=jdbc.query("""
                select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
                join user_branches ub on ub.user_id=ur.user_id and ub.organization_id=ur.organization_id
                where ur.organization_id=? and r.code='RECEPTIONIST' and ur.status='ACTIVE'
                and ub.branch_id=? and ub.status='ACTIVE' and (ur.branch_id is null or ur.branch_id=?)
                """,(rs,n)->rs.getObject(1,UUID.class),org,branch,branch);
            for(UUID recipient:recipients) send(org,branch,recipient,"fee-summary:"+operation+":"+group.getKey()+":"+activation,
                    "Doctor Consultation Fee Changes",group.getValue().stream().distinct().count()+
                    " doctors' consultation fees updated.\nBranch: "+branch+"\nEffective From: "+parts[1]+"\nStatus: "+parts[2]);
        }
    }
    @Scheduled(fixedDelayString="${hms.pricing.notification-scan-ms:30000}")
    @Transactional
    public void reconcile() {
        // Claim and enqueue occur in one transaction; reruns and multiple application nodes are safe.
        var due=jdbc.queryForList("""
            select distinct organization_id,operation_id,effective_from from service_price_versions
            where follow_up_price is not null and effective_from<=now() and effective_from>created_at
            and not exists(select 1 from doctor_fee_notification_events e
              where e.event_key=concat('activation:',operation_id,':',effective_from)) limit 100
            """);
        for(var entry:due) {
            UUID op=(UUID)entry.get("operation_id"),org=(UUID)entry.get("organization_id");
            Timestamp effective=(Timestamp)entry.get("effective_from");
            String key=jdbc.queryForObject("select concat('activation:',?::uuid,':',?::timestamptz)",String.class,op,effective);
            if(!claim(key)) continue;
            var rows=jdbc.query("select * from doctor_fee_operation_rows where operation_id=? and effective_from=?",
                    (rs,n)->new DoctorConsultationPricing.FeeRow(rs.getObject("doctor_id",UUID.class),rs.getObject("branch_id",UUID.class),
                        rs.getBigDecimal("new_fee"),rs.getBigDecimal("follow_up_fee"),rs.getTimestamp("new_effective_from").toInstant(),
                        rs.getString("reason"),rs.getObject("base_version_id",UUID.class),rs.getInt("follow_up_validity_days"),
                        rs.getTimestamp("follow_up_effective_from").toInstant()),op,effective);
            announce(org,op,rows,true);
        }
        var pending=jdbc.queryForList("""
            select d.id,u.organization_id,ub.branch_id from doctor_profiles d join users u on u.id=d.user_id
            join user_branches ub on ub.user_id=u.id and ub.organization_id=u.organization_id and ub.status='ACTIVE'
            where not exists(select 1 from service_price_versions v where v.service_id=d.id and v.organization_id=u.organization_id
             and v.follow_up_price is not null and v.effective_from<=now() and (v.branch_id=ub.branch_id or v.branch_id is null))
            and not exists(select 1 from doctor_fee_notification_events e where e.event_key=concat('pending:',d.id,':',ub.branch_id)) limit 100
            """);
        for(var row:pending) {
            UUID doctor=(UUID)row.get("id"),org=(UUID)row.get("organization_id"),branch=(UUID)row.get("branch_id");
            String key="pending:"+doctor+":"+branch;
            if(!claim(key)) continue;
            var owners=jdbc.query("""
                select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
                where ur.organization_id=? and r.code='HOSPITAL_OWNER' and ur.status='ACTIVE'
                """,(rs,n)->rs.getObject(1,UUID.class),org);
            for(UUID owner:owners) send(org,null,owner,key,"Fee Setup Required",
                    "Doctor "+doctor+" is pending consultation and follow-up fee setup for branch "+branch+".");
        }
    }
}
