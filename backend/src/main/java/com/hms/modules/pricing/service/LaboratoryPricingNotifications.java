package com.hms.modules.pricing.service;

import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.service.NotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Committed pricing operations are retried independently from financial publication. */
@Service
public class LaboratoryPricingNotifications {
    private final JdbcTemplate jdbc;
    private final NotificationService notifications;
    public LaboratoryPricingNotifications(JdbcTemplate jdbc, NotificationService notifications) {
        this.jdbc=jdbc; this.notifications=notifications;
    }
    @Scheduled(fixedDelayString="${hms.pricing.notification-scan-ms:30000}")
    @Transactional
    public void reconcile() {
        var groups=jdbc.queryForList("""
            select o.organization_id,o.id,b.id as branch_id,
            count(*) as tests,bool_or(v.effective_from>now()) as scheduled
            from laboratory_price_operations o join service_price_versions v on v.operation_id=o.id and v.lab_pricing
            join branches b on b.organization_id=o.organization_id and (v.branch_id is null or v.branch_id=b.id)
            where o.published_at is not null and not exists(select 1 from laboratory_pricing_events e
              where e.event_key=concat('published:',o.id,':',b.id))
            group by o.organization_id,o.id,b.id
            union all
            select o.organization_id,o.id,b.id as branch_id,count(*) as tests,bool_or(p.effective_from>now()) as scheduled
            from laboratory_package_price_operations o join lab_package_prices p on p.id=o.published_version_id
            join branches b on b.organization_id=o.organization_id and (p.branch_id is null or p.branch_id=b.id)
            where not exists(select 1 from laboratory_pricing_events e where e.event_key=concat('published:',o.id,':',b.id))
            group by o.organization_id,o.id,b.id limit 100
            """);
        for(var group:groups) {
            UUID org=(UUID)group.get("organization_id"),op=(UUID)group.get("id"),branch=(UUID)group.get("branch_id");
            if(jdbc.update("insert into laboratory_pricing_events(event_key) values(?) on conflict do nothing","published:"+op+":"+branch)==0) continue;
            send(org,branch,"Laboratory pricing published",group.get("tests")+" laboratory prices published. "+
                (Boolean.TRUE.equals(group.get("scheduled"))?"Includes scheduled prices.":"Effective prices are available.")+" Review the applicable price in your branch workflow.");
        }
        var due=jdbc.queryForList("""
            select v.organization_id,v.operation_id,b.id as branch_id,v.effective_from,count(*) as tests
            from service_price_versions v join branches b on b.organization_id=v.organization_id
              and (v.branch_id is null or v.branch_id=b.id)
            where v.lab_pricing and v.effective_from<=now() and v.effective_from>v.created_at
              and not exists(select 1 from laboratory_pricing_events e where
              e.event_key=concat('effective:',v.operation_id,':',b.id,':',v.effective_from))
            group by v.organization_id,v.operation_id,b.id,v.effective_from
            union all
            select o.organization_id,o.id as operation_id,b.id as branch_id,p.effective_from,count(*) as tests
            from laboratory_package_price_operations o join lab_package_prices p on p.id=o.published_version_id
            join branches b on b.organization_id=o.organization_id and (p.branch_id is null or p.branch_id=b.id)
            where p.effective_from<=now() and p.effective_from>p.created_at
              and not exists(select 1 from laboratory_pricing_events e where
                e.event_key=concat('effective:',o.id,':',b.id,':',p.effective_from))
            group by o.organization_id,o.id,b.id,p.effective_from limit 100
            """);
        for(var group:due) {
            String key=jdbc.queryForObject("select concat('effective:',?::uuid,':',?::uuid,':',?::timestamptz)",String.class,
                group.get("operation_id"),group.get("branch_id"),group.get("effective_from"));
            if(jdbc.update("insert into laboratory_pricing_events(event_key) values(?) on conflict do nothing",key)==0) continue;
            send((UUID)group.get("organization_id"),(UUID)group.get("branch_id"),"Scheduled laboratory prices effective",
                group.get("tests")+" scheduled laboratory prices are now effective in your branch workflow.");
        }
    }
    private void send(UUID org, UUID branch, String title, String body) {
        var users=jdbc.query("""
            select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
            join user_branches ub on ub.user_id=ur.user_id and ub.organization_id=ur.organization_id
            where ur.organization_id=? and ur.status='ACTIVE' and r.code in ('HOSPITAL_ADMIN','RECEPTIONIST','LAB_STAFF','LAB_TECHNICIAN')
            and ub.branch_id=? and ub.status='ACTIVE' and (ur.branch_id is null or ur.branch_id=?)
            """,(rs,n)->rs.getObject(1,UUID.class),org,branch,branch);
        for(UUID user:users) notifications.enqueue(new NotificationEvent(org,branch,user,null,"LABORATORY_PRICING_CHANGED",
            "IN_APP",null,null,Map.of(),title,body,null));
    }
}
