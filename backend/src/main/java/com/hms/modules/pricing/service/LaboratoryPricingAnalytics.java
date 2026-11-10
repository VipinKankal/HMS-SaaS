package com.hms.modules.pricing.service;

import com.hms.security.AuthorizationService;
import com.hms.common.exception.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class LaboratoryPricingAnalytics {
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    public LaboratoryPricingAnalytics(JdbcTemplate jdbc,AuthorizationService auth){this.jdbc=jdbc;this.auth=auth;}
    @Transactional(readOnly=true)
    public Map<String,Object> read(UUID branch,Instant from,Instant to){
        auth.requireRole("HOSPITAL_OWNER");UUID org=auth.requireOrganizationId();
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED","Branch unavailable in your hospital");
        Instant end=to==null?Instant.now():to,start=from==null?end.minusSeconds(30*86400L):from;
        if(!start.isBefore(end) || end.isAfter(start.plusSeconds(3660*86400L)))
            throw new BusinessValidationException("LAB_ANALYTICS_PERIOD_INVALID","Choose a period between 1 second and 10 years");
        Timestamp first=Timestamp.from(start),last=Timestamp.from(end);
        var activity=jdbc.queryForList("""
            select o.branch_id,i.lab_test_master_id as test_id,t.name as test_name,
              (o.ordered_at at time zone coalesce(org.timezone,'Asia/Kolkata'))::date as day,
              count(*) as ordered,count(*) filter(where o.status='CANCELLED' or i.status='CANCELLED') as cancelled
            from lab_order_items i join lab_orders o on o.id=i.lab_order_id
              join organizations org on org.id=o.organization_id
              join lab_test_masters t on t.id=i.lab_test_master_id and t.organization_id=o.organization_id
            where o.organization_id=? and (?::uuid is null or o.branch_id=?) and o.ordered_at>=? and o.ordered_at<?
            group by o.branch_id,i.lab_test_master_id,t.name,day order by day
            """,org,branch,branch,first,last);
        // Use the existing consultation analytics allocation convention for mixed-service invoices.
        var revenue=jdbc.queryForList("""
            select b.branch_id,li.lab_test_master_id as test_id,t.name as test_name,
              (b.issued_at at time zone coalesce(org.timezone,'Asia/Kolkata'))::date as day,
              sum(i.total_amount) as billed,
              sum(coalesce(b.paid_amount,0)*i.total_amount/nullif(b.grand_total,0)) as attributed_collections,
              sum(coalesce(ref.amount,0)*i.total_amount/nullif(b.grand_total,0)) as attributed_refunds
            from patient_bill_items i join patient_bills b on b.id=i.patient_bill_id
              join patient_charges ch on ch.id=i.patient_charge_id and ch.organization_id=b.organization_id and ch.branch_id=b.branch_id
              join lab_order_items li on li.id=ch.laboratory_order_item_id
              join lab_orders lo on lo.id=li.lab_order_id and lo.organization_id=b.organization_id and lo.branch_id=b.branch_id
              join lab_test_masters t on t.id=li.lab_test_master_id and t.organization_id=b.organization_id
              join organizations org on org.id=b.organization_id
              left join (select p.patient_bill_id,sum(r.amount) as amount from patient_refunds r
                join patient_payments p on p.id=r.patient_payment_id where r.status in ('APPROVED','PROCESSED')
                group by p.patient_bill_id) ref on ref.patient_bill_id=b.id
            where b.organization_id=? and b.status='ISSUED' and ch.status='BILLED'
              and (?::uuid is null or b.branch_id=?) and b.issued_at>=? and b.issued_at<?
            group by b.branch_id,li.lab_test_master_id,t.name,day order by day
            """,org,branch,branch,first,last);
        var changes=jdbc.queryForList("""
            select service_id as test_id,branch_id,price,selling_price,effective_from,version_number
            from service_price_versions where organization_id=? and service_kind='LAB_TEST'
              and (?::uuid is null or branch_id=? or branch_id is null) and effective_from>=? and effective_from<?
            order by effective_from
            """,org,branch,branch,first,last);
        Map<String,Object> summary=new LinkedHashMap<>();
        summary.put("ordered",activity.stream().mapToLong(r->((Number)r.get("ordered")).longValue()).sum());
        summary.put("cancelled",activity.stream().mapToLong(r->((Number)r.get("cancelled")).longValue()).sum());
        for(String key:List.of("billed","attributed_collections","attributed_refunds"))
            summary.put(key,revenue.stream().map(r->(java.math.BigDecimal)r.get(key)).filter(Objects::nonNull)
            .reduce(java.math.BigDecimal.ZERO,(total,amount)->total.add(amount)));
        return Map.of("from",start,"to",end,"summary",summary,"activity",activity,"revenue",revenue,"priceChanges",changes,
            "note","Collections and refunds are attributed by invoice-line share using the existing billing analytics convention. They are not direct test-level payment allocations. Observed changes do not establish pricing causation.");
    }
}
