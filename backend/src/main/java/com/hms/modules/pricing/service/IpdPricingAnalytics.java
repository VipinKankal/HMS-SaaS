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
            and created_at>=? and created_at<? group by service_kind,currency_code order by service_kind
            """,scope);
        return Map.of("from",start,"to",end,"admissions",admissions,"occupancy",occupancy,"charges",charges,"versions",versions,
            "attribution","Charge totals are observed posted amounts; ward/room grouping uses initial placement and is not transfer revenue allocation. No causal inference.");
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
        return Map.of("items",rows,"totalElements",jdbc.queryForObject("select count(*) from admissions where organization_id=? and (?::uuid is null or branch_id=?)",Long.class,org,branch,branch));
    }
}
