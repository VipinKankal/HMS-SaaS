package com.hms.modules.pricing.service;

import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.service.NotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** A failed queue insertion rolls back its dedup key; financial publication is independent. */
@Service
public class RadiologyPricingNotifications {
    private final JdbcTemplate jdbc;
    private final NotificationService notifications;
    public RadiologyPricingNotifications(JdbcTemplate jdbc,NotificationService notifications) {this.jdbc=jdbc;this.notifications=notifications;}
    @Scheduled(fixedDelayString="${hms.pricing.notification-scan-ms:30000}")
    @Transactional
    public void reconcile() {
        var events=jdbc.queryForList("""
            select v.id,v.organization_id,b.id as branch_id,v.effective_from,
              case when v.effective_from>now() then 'scheduled' else 'published' end as event_type
            from service_price_versions v join branches b on b.organization_id=v.organization_id and b.status='ACTIVE'
              and (v.branch_id is null or v.branch_id=b.id)
            where v.radiology_pricing
              and not exists(select 1 from service_price_versions x where x.organization_id=v.organization_id
                and x.service_kind=v.service_kind and x.service_id=v.service_id
                and x.status<>'CANCELLED' and x.effective_from<=greatest(v.effective_from,now())
                and ((x.branch_id=b.id and v.branch_id is null)
                  or (x.branch_id is not distinct from v.branch_id and x.effective_from>v.effective_from)))
              and not exists(select 1 from radiology_pricing_events e where e.event_key=concat('publication:',v.id,':',b.id))
            order by v.created_at limit 100
            """);
        for(var event:events) send(event,"publication:","scheduled".equals(event.get("event_type"))?"Imaging price scheduled":"Imaging price published");
        var due=jdbc.queryForList("""
            select v.id,v.organization_id,b.id as branch_id from service_price_versions v
            join branches b on b.organization_id=v.organization_id and b.status='ACTIVE' and (v.branch_id is null or v.branch_id=b.id)
            where v.radiology_pricing and v.effective_from>v.created_at and v.effective_from<=now()
              and not exists(select 1 from service_price_versions x where x.organization_id=v.organization_id
                and x.service_kind=v.service_kind and x.service_id=v.service_id and x.status<>'CANCELLED'
                and x.effective_from<=now() and ((v.branch_id is null and x.branch_id=b.id)
                  or (x.branch_id is not distinct from v.branch_id and x.effective_from>v.effective_from)))
              and not exists(select 1 from radiology_pricing_events e where e.event_key=concat('activation:',v.id,':',b.id))
            order by v.effective_from limit 100
            """);
        for(var event:due) send(event,"activation:","Scheduled imaging price is effective");
    }
    private void send(Map<String,Object> event,String prefix,String title) {
        UUID org=(UUID)event.get("organization_id"),branch=(UUID)event.get("branch_id");
        if(jdbc.update("insert into radiology_pricing_events(event_key) values(?) on conflict do nothing",prefix+event.get("id")+":"+branch)==0) return;
        var users=jdbc.query("""
            select distinct ur.user_id from user_roles ur join roles r on r.id=ur.role_id
            join user_branches ub on ub.user_id=ur.user_id and ub.organization_id=ur.organization_id
            join users u on u.id=ur.user_id and u.organization_id=ur.organization_id and u.status='ACTIVE'
            where ur.organization_id=? and ur.status='ACTIVE' and ub.branch_id=? and ub.status='ACTIVE'
              and (ur.branch_id is null or ur.branch_id=?) and r.code in ('HOSPITAL_ADMIN','RECEPTIONIST','RADIOLOGY_STAFF')
            """,(rs,n)->rs.getObject(1,UUID.class),org,branch,branch);
        for(UUID user:users) notifications.enqueue(new NotificationEvent(org,branch,user,null,"RADIOLOGY_PRICING_CHANGED","IN_APP",null,null,
            Map.of("priceVersionId",event.get("id").toString()),title,"Applicable imaging prices have changed. Billing resolves the effective price automatically.",null));
    }
}
