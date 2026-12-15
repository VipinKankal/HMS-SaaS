package com.hms.modules.ipd.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Bed;
import com.hms.modules.ipd.entity.BedAssignment;
import com.hms.modules.pricing.service.IpdPricingService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Service
public class IpdTariffSnapshots {
    private final IpdPricingService pricing;
    private final JdbcTemplate jdbc;
    private final IpdBillingService billing;
    public IpdTariffSnapshots(IpdPricingService pricing,JdbcTemplate jdbc,IpdBillingService billing) { this.pricing=pricing;this.jdbc=jdbc;this.billing=billing; }
    @Transactional
    public void admission(Admission admission) {
        var deposit=pricing.resolve(admission.getOrganizationId(),"IPD_DEPOSIT",admission.getOrganizationId(),admission.getBranchId(),admission.getAdmittedAt());
        if(deposit!=null) jdbc.update("insert into ipd_admission_deposit_requirements(admission_id,price_version_id,amount,currency_code,scope_branch_id,locked_at) values(?,?,?,?,?,?) on conflict do nothing",admission.getId(),deposit.versionId(),deposit.amount(),deposit.currency(),deposit.scopeBranchId(),Timestamp.from(admission.getAdmittedAt()));
        var price=pricing.resolve(admission.getOrganizationId(),"IPD_ADMISSION",admission.getOrganizationId(),admission.getBranchId(),admission.getAdmittedAt());
        if(price==null) {
            if(emergency(admission.getId())) {review(admission.getId(),"ADMISSION_TARIFF_MISSING",admission.getId());return;}
            throw new BusinessValidationException("IPD_ADMISSION_PRICING_REQUIRED","Standard admission pricing requires Owner publication; clinical advice remains available");
        }
        jdbc.update("""
            insert into ipd_admission_pricing(admission_id,organization_id,branch_id,tariff_version_id,amount,currency_code,scope_branch_id,locked_at)
            values(?,?,?,?,?,?,?,?) on conflict(admission_id) do nothing
            """,admission.getId(),admission.getOrganizationId(),admission.getBranchId(),price.versionId(),price.amount(),price.currency(),price.scopeBranchId(),Timestamp.from(admission.getAdmittedAt()));
        billing.postAdmission(admission,jdbc.queryForMap("select * from ipd_admission_pricing where admission_id=?",admission.getId()));
    }
    @Transactional
    public void occupancy(BedAssignment assignment,Bed bed,Instant at,boolean requirePrice) {
        var price=pricing.accommodation(bed.getOrganizationId(),bed.getBranchId(),bed.getId(),at);
        if(price==null) {
            if(requirePrice) throw new BusinessValidationException("IPD_ACCOMMODATION_PRICING_REQUIRED",
                    "Receptionist admissions require an effective published bed, room, or ward tariff");
            if(emergency(assignment.getAdmissionId())) {review(assignment.getAdmissionId(),"EMERGENCY_OCCUPANCY_TARIFF_MISSING",assignment.getId());return;}
            throw new BusinessValidationException("IPD_ACCOMMODATION_PRICING_REQUIRED","No applicable bed, room or ward tariff; Owner pricing or an approved financial exception is required");
        }
        assignment.setIpdTariffVersionId(price.versionId()); assignment.setIpdDailyTariff(price.amount());
        assignment.setIpdCurrencyCode(price.currency()); assignment.setIpdScopeBranchId(price.scopeBranchId());
    }
    private boolean emergency(UUID admission) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                    select 1
                    from admissions a
                    where a.id = ?
                      and (
                          a.admission_type_code = 'EMERGENCY'
                          or exists (
                              select 1
                              from admission_types t
                              where t.id = a.admission_type_id
                                and t.organization_id = a.organization_id
                                and upper(t.code) = 'EMERGENCY'
                          )
                      )
                )
                """, Boolean.class, admission));
    }
    private void review(UUID admission,String type,UUID source) {
        jdbc.update("insert into ipd_financial_review_requests(id,admission_id,review_type,source_id,reason) values(?,?,?,?,?) on conflict do nothing",UUID.randomUUID(),admission,type,source,"Emergency clinical care continued without a financial default; Owner reconciliation is required before financial clearance");
    }
    public void lockAdmission(UUID admission) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"ipd-occupancy:"+admission);
    }
}
