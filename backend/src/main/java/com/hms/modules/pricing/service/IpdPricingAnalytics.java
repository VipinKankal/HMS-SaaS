package com.hms.modules.pricing.service;

import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class IpdPricingAnalytics {
    private final JdbcTemplate jdbc; private final AuthorizationService auth; private final IpdPricingService pricing;
    public IpdPricingAnalytics(JdbcTemplate jdbc,AuthorizationService auth,IpdPricingService pricing) { this.jdbc=jdbc;this.auth=auth;this.pricing=pricing; }
    @Transactional(readOnly=true)
    public Map<String,Object> overview(UUID branch,Instant from,Instant to) {
        auth.requireRole("HOSPITAL_OWNER");UUID org=auth.requireOrganizationId();pricing.branch(org,branch);
        Instant end=to==null?Instant.now():to,start=from==null?end.minusSeconds(30L*86400):from;
        if(!end.isAfter(start)) throw new com.hms.common.exception.BusinessValidationException("IPD_DATE_RANGE_INVALID","End must follow start");
        Object[] scope={org,branch,branch,Timestamp.from(start),Timestamp.from(end)};
        var admissions=jdbc.queryForMap("""
            select count(*) as admissions,count(*) filter(where status='ADMITTED') as open_admissions from admissions
            where organization_id=? and (?::uuid is null or branch_id=?) and admitted_at>=? and admitted_at<?
            """,scope);
        var occupancy=jdbc.queryForMap("""
            select coalesce(sum(extract(epoch from (least(coalesce(x.released_at,now()),?)-greatest(x.assigned_at,?))))/3600,0) as occupied_hours
            from bed_assignments x join admissions a on a.id=x.admission_id
            where a.organization_id=? and (?::uuid is null or a.branch_id=?) and x.assigned_at<? and coalesce(x.released_at,now())>?
            """,Timestamp.from(end),Timestamp.from(start),org,branch,branch,Timestamp.from(end),Timestamp.from(start));
        var charges=jdbc.queryForList("""
            select a.branch_id,b.name as branch_name,w.name as ward_name,r.room_number,
              coalesce(sum(c.gross_amount),0) as posted_gross_charges,count(*) as charge_count
            from patient_charges c join admissions a on a.id=c.admission_id left join branches b on b.id=a.branch_id
            left join ipd_charge_sources s on s.patient_charge_id=c.id
            left join bed_assignments x on x.id=(select z.id from bed_assignments z where z.admission_id=a.id order by z.assigned_at limit 1)
            left join beds d on d.id=x.bed_id left join wards w on w.id=d.ward_id left join rooms r on r.id=d.room_id
            where a.organization_id=? and (?::uuid is null or a.branch_id=?) and c.charge_date>=? and c.charge_date<?
            group by a.branch_id,b.name,w.name,r.room_number order by b.name,w.name
            """,scope);
        var versions=jdbc.queryForList("""
            select service_kind,currency_code,count(*) as published_versions,min(price) as minimum_price,max(price) as maximum_price
            from service_price_versions where organization_id=? and ipd_pricing and (?::uuid is null or branch_id=? or branch_id is null)
            and (service_kind not in ('IPD_WARD','IPD_ROOM','IPD_BED') or exists (
                 select 1 from ipd_pricing_inventory i where i.kind=service_price_versions.service_kind
                   and i.service_id=service_price_versions.service_id and i.branch_id=service_price_versions.branch_id
                   and (i.facility_setup_id is null or exists (select 1 from facility_setup_batches fs
                        where fs.id=i.facility_setup_id and fs.setup_status='SETUP_COMPLETED'))))
            and created_at>=? and created_at<? group by service_kind,currency_code order by service_kind
            """,scope);
        var allocations=jdbc.queryForList("""
            select b.branch_id,w.name as ward_name,r.room_number,v.id as tariff_version_id,
             coalesce(sum(z.amount),0) as accommodation_charge
            from ipd_charge_sources s join admissions a on a.id=s.admission_id
            cross join lateral jsonb_to_recordset(coalesce(s.calculation->'cycle'->'allocations',s.calculation->'allocations','[]'::jsonb))
             as z("assignmentId" uuid,"versionId" uuid,amount numeric)
            join bed_assignments x on x.id=z."assignmentId" join beds b on b.id=x.bed_id
            left join wards w on w.id=b.ward_id left join rooms r on r.id=b.room_id
            left join service_price_versions v on v.id=z."versionId"
            where a.organization_id=? and (?::uuid is null or a.branch_id=?) and s.created_at>=? and s.created_at<?
            group by b.branch_id,w.name,r.room_number,v.id order by w.name,r.room_number
            """,scope);
        var finance=jdbc.queryForMap("""
            with cohort as (select distinct b.* from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id
             join patient_charges c on c.id=i.patient_charge_id join admissions a on a.id=c.admission_id
             where a.organization_id=? and (?::uuid is null or a.branch_id=?) and a.admitted_at>=? and a.admitted_at<? and b.status='ISSUED')
            select coalesce(sum(grand_total),0) as issued_invoice_total,coalesce(sum(discount_amount),0) as discounts,
             coalesce(sum(tax_amount),0) as taxes,coalesce(sum(outstanding_amount),0) as outstanding,
             (select coalesce(sum(p.amount),0) from patient_payments p join cohort c on c.id=p.patient_bill_id where p.status in ('SUCCESS','COMPLETED')) as received_payments,
             (select coalesce(sum(r.amount),0) from patient_refunds r join patient_payments p on p.id=r.patient_payment_id join cohort c on c.id=p.patient_bill_id where r.status='PROCESSED') as processed_refunds
            from cohort
            """,scope);
        var packages=jdbc.queryForMap("""
            select count(*) as package_activations,coalesce(sum(p.amount),0) as locked_package_gross
            from ipd_package_activations p where p.organization_id=? and (?::uuid is null or p.branch_id=?) and p.activated_at>=? and p.activated_at<?
            """,scope);
        var result=new LinkedHashMap<String,Object>();
        result.put("from",start);result.put("to",end);result.put("admissions",admissions);result.put("occupancy",occupancy);
        result.put("charges",charges);result.put("versions",versions);result.put("accommodationAllocations",allocations);result.put("financialTotals",finance);result.put("packages",packages);
        result.put("attribution","Posted charges are observed amounts. Accommodation allocations follow actual transfer segments and tariff versions. Financial totals use the admission-date cohort; package totals use activation dates. Deposits are not counted again as revenue. No causal inference.");
        return result;
    }
    @Transactional(readOnly=true)
    public Map<String,Object> reconciliation(UUID branch,int page,int size) {
        auth.requireRole("HOSPITAL_OWNER");UUID org=auth.requireOrganizationId();pricing.branch(org,branch);int limit=Math.clamp(size,1,100);
        var rows=jdbc.queryForList("""
            select a.id,a.admission_number,a.branch_id,a.status,a.admitted_at,a.discharge_at,
             exists(select 1 from ipd_admission_pricing p where p.admission_id=a.id) as admission_snapshot_present,
             (select count(*) from bed_assignments x where x.admission_id=a.id and x.ipd_tariff_version_id is null) as missing_occupancy_snapshots,
             (select count(*) from patient_charges c where c.admission_id=a.id and c.status='ACTIVE') as unbilled_charges
            from admissions a where a.organization_id=? and (?::uuid is null or a.branch_id=?)
            order by a.admitted_at desc,a.id limit ? offset ?
            """,org,branch,branch,limit,Math.max(0,page)*limit);
        return Map.of("items",rows,"totalElements",jdbc.queryForObject("""
            select count(*) from admissions a where a.organization_id=? and (?::uuid is null or a.branch_id=?)
            """,Long.class,org,branch,branch));
    }
}
