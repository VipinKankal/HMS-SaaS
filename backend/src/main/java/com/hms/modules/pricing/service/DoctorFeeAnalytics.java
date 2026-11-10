package com.hms.modules.pricing.service;

import com.hms.security.AuthorizationService;
import com.hms.common.exception.BusinessValidationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class DoctorFeeAnalytics {
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;

    public DoctorFeeAnalytics(JdbcTemplate jdbc, AuthorizationService auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> read(UUID branch, UUID doctor, UUID version, String type, Instant from, Instant to) {
        auth.requireRole("HOSPITAL_OWNER");
        UUID org = auth.requireOrganizationId();
        if (type != null && !Set.of("NEW", "FOLLOW_UP").contains(type))
            throw new BusinessValidationException("FEE_ANALYTICS_TYPE_INVALID", "Use NEW or FOLLOW_UP");
        Instant end = to == null ? Instant.now() : to, start = from == null ? end.minusSeconds(30 * 86400L) : from;
        if (!start.isBefore(end) || end.isAfter(start.plusSeconds(3660 * 86400L)))
            throw new BusinessValidationException("FEE_ANALYTICS_PERIOD_INVALID",
                    "Choose a period between 1 second and 10 years");
        Timestamp pivot = null;
        UUID comparisonDoctor = doctor;
        UUID comparisonBranch = branch;
        Map<String, Object> comparisonVersion = null;
        if (version != null) {
            var versions = jdbc.queryForList("""
                    select service_id,branch_id,effective_from,version_number,price,follow_up_price
                    from service_price_versions
                    where id=? and organization_id=? and service_kind='DOCTOR_FEE' and follow_up_price is not null
                    """, version, org);
            if (versions.isEmpty())
                throw new BusinessValidationException("FEE_VERSION_NOT_FOUND", "Version not found");
            comparisonVersion = versions.getFirst();
            UUID selectedDoctor = (UUID) comparisonVersion.get("service_id");
            UUID selectedBranch = (UUID) comparisonVersion.get("branch_id");
            if (doctor != null && !doctor.equals(selectedDoctor))
                throw new BusinessValidationException("FEE_ANALYTICS_DOCTOR_MISMATCH",
                        "The selected version belongs to a different doctor");
            if (branch != null && selectedBranch != null && !branch.equals(selectedBranch))
                throw new BusinessValidationException("FEE_ANALYTICS_BRANCH_MISMATCH",
                        "The selected version belongs to a different branch");
            comparisonDoctor = selectedDoctor;
            comparisonBranch = branch != null ? branch : selectedBranch;
            pivot = (Timestamp) comparisonVersion.get("effective_from");
        }
        var volume = jdbc.queryForList(
                """
                        select (c.completed_at at time zone coalesce(o.timezone,'Asia/Kolkata'))::date as day,
                         case when ?::timestamptz is null then 'PERIOD' when c.completed_at<? then 'BEFORE' else 'AFTER' end as comparison,
                         count(*) filter(where coalesce(a.consultation_fee_type,'NEW')='NEW') as new_consultations,
                         count(*) filter(where a.consultation_fee_type='FOLLOW_UP') as follow_ups
                        from consultations c join opd_visits v on v.id=c.opd_visit_id
                         join organizations o on o.id=v.organization_id
                         left join appointments a on a.id=v.appointment_id
                         join doctor_profiles d on d.user_id=c.doctor_id or d.id=c.doctor_id
                        where v.organization_id=? and c.status='COMPLETED' and c.previous_consultation_id is null
                         and v.status not in ('CANCELLED','NO_SHOW') and c.completed_at>=? and c.completed_at<?
                         and (?::uuid is null or v.branch_id=?) and (?::uuid is null or d.id=?)
                         and (?::varchar is null or coalesce(a.consultation_fee_type,'NEW')=?)
                        group by day,comparison order by day
                        """,
                pivot, pivot, org, Timestamp.from(start), Timestamp.from(end), comparisonBranch, comparisonBranch,
                comparisonDoctor, comparisonDoctor, type, type);
        // Invoice items keep historical amounts. Refunds and collections use the
        // existing proportional allocation definition.
        var revenue = jdbc.queryForList(
                """
                        select (b.issued_at at time zone coalesce(o.timezone,'Asia/Kolkata'))::date as day,
                         case when ?::timestamptz is null then 'PERIOD' when b.issued_at<? then 'BEFORE' else 'AFTER' end as comparison,
                         sum(i.total_amount) as billed,
                         sum(coalesce(b.paid_amount,0)*i.total_amount/nullif(b.grand_total,0)) as collected,
                         sum(coalesce(ref.amount,0)*i.total_amount/nullif(b.grand_total,0)) as refunded
                        from patient_bill_items i join patient_bills b on b.id=i.patient_bill_id
                         join patient_charges ch on ch.id=i.patient_charge_id and ch.organization_id=b.organization_id and ch.branch_id=b.branch_id
                         join service_masters s on s.id=ch.service_id and s.organization_id=b.organization_id
                         join opd_visits v on v.id=ch.opd_visit_id and v.organization_id=b.organization_id and v.branch_id=b.branch_id
                         join appointments a on a.id=v.appointment_id and a.organization_id=b.organization_id and a.branch_id=b.branch_id
                         join organizations o on o.id=b.organization_id
                         left join (select p.patient_bill_id,sum(r.amount) as amount from patient_refunds r
                           join patient_payments p on p.id=r.patient_payment_id where r.status in ('APPROVED','PROCESSED')
                           group by p.patient_bill_id) ref on ref.patient_bill_id=b.id
                        where b.organization_id=? and b.status='ISSUED' and b.issued_at>=? and b.issued_at<?
                         and ch.status='BILLED' and a.status not in ('CANCELLED','NO_SHOW')
                         and upper(s.service_type) in ('CONSULTATION','DOCTOR_CONSULTATION','DOCTOR_FEE')
                         and (?::uuid is null or b.branch_id=?) and (?::uuid is null or a.doctor_id=?)
                         and (?::varchar is null or a.consultation_fee_type=?)
                        group by day,comparison order by day
                        """,
                pivot, pivot, org, Timestamp.from(start), Timestamp.from(end), comparisonBranch, comparisonBranch,
                comparisonDoctor, comparisonDoctor, type, type);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("newConsultations",
                volume.stream().mapToLong(v -> ((Number) v.get("new_consultations")).longValue()).sum());
        summary.put("followUps", volume.stream().mapToLong(v -> ((Number) v.get("follow_ups")).longValue()).sum());
        for (String key : List.of("billed", "collected", "refunded")) {
            BigDecimal total = BigDecimal.ZERO;
            for (Map<String, Object> row : revenue) {
                Object amount = row.get(key);
                if (amount instanceof BigDecimal value)
                    total = total.add(value);
            }
            summary.put(key, total);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("from", start);
        result.put("to", end);
        result.put("summary", summary);
        result.put("volume", volume);
        result.put("revenue", revenue);
        if (comparisonVersion != null) {
            Map<String, Object> comparison = new LinkedHashMap<>();
            comparison.put("versionId", version);
            comparison.put("effectiveFrom", Objects.requireNonNull(pivot).toInstant());
            comparison.put("doctorId", comparisonDoctor);
            comparison.put("branchId", comparisonBranch);
            comparison.put("mode", "SAME_SCOPE_BEFORE_AFTER");
            result.put("comparison", comparison);
        }
        result.put("note",
                "Observed activity and attributed billing; fee changes do not establish causation. A selected fee version compares all activity for its doctor and branch scope before and after its effective time; it does not filter away earlier fee versions.");
        return result;
    }
}
