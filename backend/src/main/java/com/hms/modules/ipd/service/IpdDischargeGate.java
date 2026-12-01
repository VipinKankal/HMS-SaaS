package com.hms.modules.ipd.service;

import com.hms.common.exception.BusinessValidationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class IpdDischargeGate {
    private final JdbcTemplate jdbc; private final IpdBillingService billing;
    public IpdDischargeGate(JdbcTemplate jdbc,IpdBillingService billing) {this.jdbc=jdbc;this.billing=billing;}
    public void medical(UUID admission) {
        var scopedAdmission=billing.admission(admission,true);
        if(!Boolean.TRUE.equals(jdbc.queryForObject("""
            select exists(
                select 1
                from discharge_clearances c
                where c.organization_id=? and c.branch_id=? and c.admission_id=?
                  and c.clearance_type='MEDICAL' and c.status='APPROVED'
                  and exists (
                    select 1 from ipd_medical_clearance_decisions d
                    where d.id = (
                        select latest.id
                        from ipd_medical_clearance_decisions latest
                        where latest.clearance_id = c.id
                          and latest.event_type in ('DECISION', 'LEGACY_DECISION')
                          and latest.decision is not null
                        order by latest.decided_at desc, latest.id desc
                        limit 1
                    )
                      and d.event_type = 'DECISION'
                      and d.decision = 'APPROVED'
                      and d.authorization_type in ('TREATING_DOCTOR', 'COVERING_DOCTOR')
                  )
            )
            """,Boolean.class,scopedAdmission.get("organization_id"),scopedAdmission.get("branch_id"),admission)))
            throw new BusinessValidationException("IPD_MEDICAL_CLEARANCE_REQUIRED","Doctor medical clearance is required before closing occupancy");
    }
    public void finalization(UUID admission) {
        medical(admission);
        billing.requireSettlement(admission);
    }
}
