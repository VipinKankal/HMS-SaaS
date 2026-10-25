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
        billing.admission(admission,true);
        if(!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from discharge_clearances where admission_id=? and clearance_type='MEDICAL' and status='CLEARED')",Boolean.class,admission)))
            throw new BusinessValidationException("IPD_MEDICAL_CLEARANCE_REQUIRED","Doctor medical clearance is required before closing occupancy");
    }
    public void finalization(UUID admission) {
        medical(admission);
        if(!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from discharge_clearances where admission_id=? and clearance_type='BILLING' and status='CLEARED')",Boolean.class,admission)))
            throw new BusinessValidationException("IPD_BILLING_CLEARANCE_REQUIRED","Authorized financial clearance is required before discharge finalization");
        billing.requireSettlement(admission);
    }
}
