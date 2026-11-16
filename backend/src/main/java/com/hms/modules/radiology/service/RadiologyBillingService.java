package com.hms.modules.radiology.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.pricing.service.RadiologyPricing;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

/** A clinical order can exist unpriced. Charging requires an effective server-resolved version. */
@Service
public class RadiologyBillingService {
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final RadiologyPricing prices;
    private final AuditService audit;
    private final com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage ipdPackages;
    public RadiologyBillingService(JdbcTemplate jdbc, AuthorizationService auth, RadiologyPricing prices, AuditService audit,
                                   com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage ipdPackages) {
        this.jdbc=jdbc;this.auth=auth;this.prices=prices;this.audit=audit;this.ipdPackages=ipdPackages;
    }
    private Map<String,Object> order(UUID id) {
        auth.requireAnyRole("HOSPITAL_OWNER","HOSPITAL_ADMIN","RECEPTIONIST");
        UUID org=auth.requireOrganizationId(),branch=auth.requireBranchId();
        var rows=jdbc.queryForList("select o.*,p.name as procedure_name from radiology_orders o join radiology_procedures p on p.id=o.procedure_id and p.organization_id=o.organization_id where o.id=? and o.organization_id=? and o.branch_id=?",id,org,branch);
        if(rows.isEmpty()) throw new AuthorizationException("RADIOLOGY_ORDER_DENIED","Order unavailable in this branch");
        var row=rows.getFirst();
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from patients where id=? and organization_id=?",Integer.class,row.get("patient_id"),org)))
            throw new AuthorizationException("RADIOLOGY_PATIENT_DENIED","Patient unavailable in this hospital");
        if(row.get("opd_visit_id")!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from opd_visits where id=? and organization_id=? and branch_id=? and patient_id=?",Integer.class,row.get("opd_visit_id"),org,branch,row.get("patient_id"))))
            throw new AuthorizationException("RADIOLOGY_VISIT_DENIED","Order visit does not match this branch and patient");
        if(row.get("admission_id")!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from admissions where id=? and organization_id=? and branch_id=? and patient_id=?",Integer.class,row.get("admission_id"),org,branch,row.get("patient_id"))))
            throw new AuthorizationException("RADIOLOGY_ADMISSION_DENIED","Order admission does not match this branch and patient");
        return rows.getFirst();
    }
    @Transactional(readOnly=true)
    public Object preview(UUID id) {
        var order=order(id);
        var existing=jdbc.queryForList("select * from patient_charges where radiology_order_id=?",id);
        if(!existing.isEmpty()) return existing.getFirst();
        if("CANCELLED".equals(order.get("status"))) throw new BusinessValidationException("RADIOLOGY_ORDER_CANCELLED","Cancelled orders cannot be charged");
        var price=prices.resolve((UUID)order.get("organization_id"),(UUID)order.get("procedure_id"),(UUID)order.get("branch_id"),Instant.now());
        if(price==null) throw new BusinessValidationException("RADIOLOGY_PRICING_PENDING","Publish an applicable imaging price before billing");
        return price;
    }
    @Transactional
    public Map<String,Object> charge(UUID id) {
        auth.requireAnyRole("HOSPITAL_ADMIN","RECEPTIONIST"); auth.requirePermission("PATIENT_CHARGE_CREATE");
        var order=order(id);
        jdbc.queryForObject("select id from radiology_orders where id=? for update",UUID.class,id);
        order=order(id);
        var existing=jdbc.queryForList("select * from patient_charges where radiology_order_id=?",id);
        if(!existing.isEmpty()) return existing.getFirst();
        if("CANCELLED".equals(order.get("status"))) throw new BusinessValidationException("RADIOLOGY_ORDER_CANCELLED","Cancelled orders cannot be charged");
        // Resolve at billing time, and preserve that decision independently of later versions.
        var price=(RadiologyPricing.Effective)preview(id);
        var amount=price.price();
        if(order.get("admission_id")!=null && ipdPackages.consume((UUID)order.get("admission_id"),"RADIOLOGY",id,(UUID)order.get("procedure_id"),amount,price.versionId())) amount=java.math.BigDecimal.ZERO;
        UUID charge=UUID.randomUUID();
        jdbc.update("""
            insert into patient_charges(id,organization_id,branch_id,patient_id,service_id,opd_visit_id,admission_id,
              quantity,unit_price,gross_amount,charge_date,status,created_by,created_at,updated_at,
              radiology_order_id,radiology_pricing_version_id,radiology_currency_code,radiology_procedure_name)
            values(?,?,?,?,?,?,?,1,?,?,now(),'ACTIVE',?,now(),now(),?,?,?,?)
            """,charge,order.get("organization_id"),order.get("branch_id"),order.get("patient_id"),order.get("procedure_id"),
            order.get("opd_visit_id"),order.get("admission_id"),amount,amount,auth.currentUserId(),id,price.versionId(),price.currency(),order.get("procedure_name"));
        audit.record(AuditService.AuditEntry.of("RADIOLOGY_BILLING","CREATE_CHARGE","PatientCharge",charge)
            .withOrganization((UUID)order.get("organization_id")).withPatient((UUID)order.get("patient_id")));
        return jdbc.queryForMap("select * from patient_charges where id=?",charge);
    }
}
