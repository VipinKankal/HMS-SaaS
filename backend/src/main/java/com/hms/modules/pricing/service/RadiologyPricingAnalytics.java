package com.hms.modules.pricing.service;

import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class RadiologyPricingAnalytics {
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final RadiologyPricing pricing;
    public RadiologyPricingAnalytics(JdbcTemplate jdbc,AuthorizationService auth,RadiologyPricing pricing) {this.jdbc=jdbc;this.auth=auth;this.pricing=pricing;}
    @Transactional(readOnly=true)
    public Map<String,Object> read(UUID branch,UUID procedure,UUID modality,Instant from,Instant to) {
        auth.requireRole("HOSPITAL_OWNER"); UUID org=auth.requireOrganizationId(); pricing.branch(org,branch);
        Instant end=to==null?Instant.now():to,start=from==null?end.minusSeconds(30L*86400):from;
        if(!start.isBefore(end)) throw new com.hms.common.exception.BusinessValidationException("RADIOLOGY_DATE_RANGE","Start must precede end");
        var catalog=pricing.catalog(branch,null).stream().filter(r->(procedure==null || procedure.equals(r.get("id")))
            && (modality==null || modality.equals(r.get("modality_id")))).toList();
        long pending=catalog.stream().filter(r->r.get("current_version_id")==null).count();
        var serviceRows=jdbc.queryForList("""
            select o.procedure_id,p.name,o.branch_id,count(*) as order_volume,
              coalesce(sum(c.gross_amount),0) as charged_amount,
              coalesce(sum(case when b.status not in ('DRAFT','CANCELLED') then bi.total_amount else 0 end),0) as billed_amount
            from radiology_orders o join radiology_procedures p on p.id=o.procedure_id and p.organization_id=o.organization_id
            left join patient_charges c on c.radiology_order_id=o.id and c.status in ('ACTIVE','BILLED')
            left join patient_bill_items bi on bi.patient_charge_id=c.id
            left join patient_bills b on b.id=bi.patient_bill_id and b.organization_id=o.organization_id and b.branch_id=o.branch_id
            where o.organization_id=? and (?::uuid is null or o.branch_id=?) and (?::uuid is null or o.procedure_id=?)
              and (?::uuid is null or p.modality_id=?)
              and o.ordered_at>=? and o.ordered_at<?
            group by o.procedure_id,p.name,o.branch_id order by p.name
            """,org,branch,branch,procedure,procedure,modality,modality,Timestamp.from(start),Timestamp.from(end));
        var collections=jdbc.queryForList("""
            with eligible as (
              select b.id from patient_bills b where b.organization_id=? and b.status not in ('DRAFT','CANCELLED')
                and (?::uuid is null or b.branch_id=?)
                and exists(select 1 from patient_bill_items i where i.patient_bill_id=b.id)
                and not exists(select 1 from patient_bill_items i left join patient_charges c on c.id=i.patient_charge_id
                  left join radiology_procedures s on s.id=c.service_id and s.organization_id=b.organization_id
                  where i.patient_bill_id=b.id and (c.radiology_order_id is null or (?::uuid is not null and c.service_id<>?)
                    or (?::uuid is not null and s.modality_id is distinct from ?::uuid)))
            )
            select 'COLLECTED' as metric,p.currency_code,coalesce(sum(p.amount),0) as amount
              from patient_payments p join eligible b on b.id=p.patient_bill_id
              where p.status in ('SUCCESS','COMPLETED') and p.paid_at>=? and p.paid_at<? group by p.currency_code
            union all
            select 'REFUNDED',p.currency_code,coalesce(sum(r.amount),0)
              from patient_refunds r join patient_payments p on p.id=r.patient_payment_id join eligible b on b.id=p.patient_bill_id
              where r.status='PROCESSED' and r.processed_at>=? and r.processed_at<? group by p.currency_code
            """,org,branch,branch,procedure,procedure,modality,modality,Timestamp.from(start),Timestamp.from(end),Timestamp.from(start),Timestamp.from(end));
        Map<String,Object> result=new LinkedHashMap<>(Map.of("totalServices",catalog.size(),"unpricedServices",pending,"pricedServices",catalog.size()-pending,
            "scheduledRevisions",catalog.stream().filter(r->r.get("scheduled_price")!=null).count(),"services",serviceRows,
            "from",start,"to",end,"collectionAttribution","Collections and refunds include only issued bills whose every item matches the imaging filters. Mixed-bill imaging allocations are unavailable. Payments use paid date; refunds use processed date.",
            "history",pricing.history(procedure,branch)));
        result.put("collections",collections);return result;
    }
}
