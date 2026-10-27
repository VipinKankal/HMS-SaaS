package com.hms.modules.ipdpackage.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.ipd.service.IpdAccommodationCalculator.Segment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Package time windows split occupancy, but never reset the admission's billing clock. */
@Service
public class IpdPackageAccommodation {
    private final JdbcTemplate jdbc;
    public IpdPackageAccommodation(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public List<Segment> apply(UUID admission,List<Segment> original) {
        var packages=jdbc.queryForList("select * from ipd_package_activations where admission_id=? and includes_accommodation order by activated_at",admission);
        if(packages.isEmpty()) return original;
        List<Segment> result=new ArrayList<>();
        for(var s:original) {
            if(s.start()==null || s.end()==null) {result.add(s);continue;}
            TreeSet<Instant> times=new TreeSet<>();times.add(s.start());times.add(s.end());
            for(var p:packages) for(String key:List.of("activated_at","coverage_end")) {
                Instant cut=((Timestamp)p.get(key)).toInstant();if(cut.isAfter(s.start()) && cut.isBefore(s.end())) times.add(cut);
            }
            var boundaries=new ArrayList<>(times);
            for(int i=1;i<boundaries.size();i++) {
                Instant start=boundaries.get(i-1),end=boundaries.get(i);BigDecimal effective=s.dailyTariff();
                for(var p:packages) {
                    if(start.isBefore(((Timestamp)p.get("activated_at")).toInstant()) || !start.isBefore(((Timestamp)p.get("coverage_end")).toInstant())) continue;
                    if(effective==null) throw new BusinessValidationException("IPD_PACKAGE_TARIFF_REQUIRED","Package accommodation requires historical occupancy tariffs");
                    var categories=jdbc.queryForList("""
                        select case when v.service_kind='IPD_WARD' then w.ward_type else r.room_type end as category
                        from bed_assignments x join beds b on b.id=x.bed_id left join wards w on w.id=b.ward_id
                        left join rooms r on r.id=b.room_id join service_price_versions v on v.id=? where x.id=?
                        """,p.get("accommodation_tariff_version_id"),s.assignmentId());
                    if(categories.isEmpty() || categories.getFirst().get("category")==null)
                        throw new BusinessValidationException("IPD_PACKAGE_CATEGORY_REVIEW_REQUIRED","Occupancy has no validated accommodation category; upgrade eligibility cannot be inferred");
                    boolean same=p.get("accommodation_category") instanceof String included
                        && included.equalsIgnoreCase(String.valueOf(categories.getFirst().get("category")));
                    if(same) effective=BigDecimal.ZERO;
                    else {
                        if(!Boolean.TRUE.equals(p.get("upgrades_allowed"))) throw new BusinessValidationException("IPD_PACKAGE_CATEGORY_REVIEW_REQUIRED","Unapproved accommodation category change requires package financial review");
                        effective=effective.subtract((BigDecimal)p.get("accommodation_daily_tariff")).max(BigDecimal.ZERO);
                    }
                }
                result.add(new Segment(s.assignmentId(),s.versionId(),start,end,effective,s.currency()));
            }
        }
        return result;
    }
}
