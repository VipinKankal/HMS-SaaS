package com.hms.modules.pricing.service;

import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.service.NotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Source events and notification enqueue commit together; the existing delivery worker retries delivery. */
@Service
public class IpdPricingNotifications {
    private final JdbcTemplate jdbc; private final NotificationService notifications;
    public IpdPricingNotifications(JdbcTemplate jdbc,NotificationService notifications) {this.jdbc=jdbc;this.notifications=notifications;}
    @Scheduled(fixedDelayString="${hms.pricing.notification-scan-ms:30000}",initialDelayString="${hms.pricing.notification-initial-delay-ms:30000}")
    @Transactional
    public void reconcile() {
        var groups=jdbc.queryForList("""
            select o.organization_id,o.id,b.id as branch_id,bool_or(v.effective_from>now()) as scheduled,count(*) as prices
            from ipd_price_operations o join service_price_versions v on v.operation_id=o.id and v.ipd_pricing
            join branches b on b.organization_id=o.organization_id and (v.branch_id is null or b.id=v.branch_id)
            where o.published_at is not null and not exists(select 1 from ipd_pricing_events e where e.event_key=concat('published:',o.id,':',b.id))
            group by o.organization_id,o.id,b.id limit 100
            """);
        for(var g:groups) {
            String key="published:"+g.get("id")+":"+g.get("branch_id");
            if(claim(key)) send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),false,"IPD pricing published",
                g.get("prices")+" IPD prices published."+(Boolean.TRUE.equals(g.get("scheduled"))?" Includes scheduled prices.":""));
        }
        var due=jdbc.queryForList("""
            select v.organization_id,v.id,b.id as branch_id from service_price_versions v
            join branches b on b.organization_id=v.organization_id and (v.branch_id is null or b.id=v.branch_id)
            where v.ipd_pricing and v.effective_from<=now() and v.effective_from>v.created_at
            and not exists(select 1 from ipd_pricing_events e where e.event_key=concat('effective:',v.id,':',b.id)) limit 100
            """);
        for(var g:due) if(claim("effective:"+g.get("id")+":"+g.get("branch_id")))
            send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),false,"Scheduled IPD price effective","A published IPD tariff is now effective. Existing locked occupancy tariffs are preserved.");
        var pending=jdbc.queryForList("""
            select i.organization_id,i.branch_id,i.kind,i.service_id from ipd_pricing_inventory i
            where i.kind not in ('IPD_ADMISSION','IPD_DEPOSIT') and not exists(select 1 from service_price_versions p
             where p.organization_id=i.organization_id and p.service_kind=i.kind and p.service_id=i.service_id and p.ipd_pricing)
            and not exists(select 1 from ipd_pricing_events e where e.event_key=concat('inventory:',i.kind,':',i.service_id)) limit 100
            """);
        for(var g:pending) if(claim("inventory:"+g.get("kind")+":"+g.get("service_id")))
            send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),true,"IPD inventory requires pricing","New IPD inventory is available for Owner pricing review.");
        var financial=jdbc.queryForList("""
            select a.organization_id,a.branch_id,r.id from ipd_financial_review_requests r join admissions a on a.id=r.admission_id
            where not exists(select 1 from ipd_pricing_events e where e.event_key=concat('financial-review:',r.id)) limit 100
            """);
        for(var g:financial) if(claim("financial-review:"+g.get("id")))
            send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),true,"IPD financial review required","Emergency care continued with incomplete financial setup. Review the admission reconciliation queue.");
        var ledger=jdbc.queryForList("""
            select a.organization_id,a.branch_id,f.id,f.entry_type from ipd_financial_entries f join admissions a on a.id=f.admission_id
            where not exists(select 1 from ipd_pricing_events e where e.event_key=concat('ledger:',f.id)) limit 100
            """);
        for(var g:ledger) if(claim("ledger:"+g.get("id")))
            send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),false,"IPD financial ledger updated","An authorized "+g.get("entry_type")+" was recorded. Review financial reconciliation for details.");
        var transfers=jdbc.queryForList("""
            select a.organization_id,a.branch_id,x.id from bed_assignments x join admissions a on a.id=x.admission_id
            where x.ipd_tariff_version_id is not null and exists(select 1 from bed_assignments previous
             where previous.admission_id=x.admission_id and previous.assigned_at<x.assigned_at)
            and not exists(select 1 from ipd_pricing_events e where e.event_key=concat('transfer:',x.id)) limit 100
            """);
        for(var g:transfers) if(claim("transfer:"+g.get("id")))
            send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),false,"IPD transfer billing segment recorded","An authorized transfer started a new locked tariff segment. The admission billing clock is preserved.");
        var clearances=jdbc.queryForList("""
            select c.organization_id,c.branch_id,concat('clearance:',c.id,':',c.updated_at) as event_key
            from discharge_clearances c where c.clearance_type='BILLING' and c.status='CLEARED'
            and not exists(select 1 from ipd_pricing_events e where e.event_key=concat('clearance:',c.id,':',c.updated_at)) limit 100
            """);
        for(var g:clearances) if(claim((String)g.get("event_key")))
            send((UUID)g.get("organization_id"),(UUID)g.get("branch_id"),false,"IPD financial clearance updated","Authorized billing clearance has been recorded. Medical clearance remains a separate clinical decision.");
    }
    private boolean claim(String key) {return jdbc.update("insert into ipd_pricing_events(event_key) values(?) on conflict do nothing",key)>0;}
    private void send(UUID org,UUID branch,boolean ownersOnly,String title,String body) {
        var users=jdbc.query("""
            select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id join users u on u.id=ur.user_id
            where ur.organization_id=? and ur.status='ACTIVE' and u.status='ACTIVE'
            and ((r.code='HOSPITAL_OWNER' and (ur.branch_id is null or ur.branch_id=?)) or
             (not ? and r.code in ('HOSPITAL_ADMIN','RECEPTIONIST') and (ur.branch_id is null or ur.branch_id=?)
              and exists(select 1 from user_branches ub where ub.organization_id=ur.organization_id and ub.user_id=ur.user_id and ub.branch_id=? and ub.status='ACTIVE')))
            """,(rs,n)->rs.getObject(1,UUID.class),org,branch,ownersOnly,branch,branch);
        for(UUID user:users) notifications.enqueue(new NotificationEvent(org,branch,user,null,"IPD_PRICING_CHANGED","IN_APP",null,null,
            Map.of(),title,body,null));
    }
}
