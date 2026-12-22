package com.hms.modules.radiology.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.pricing.service.RadiologyPricing;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

/** A bookable clinical order requires an effective server-resolved price. */
@Service
public class RadiologyBillingService {
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final RadiologyPricing prices;
    private final AuditService audit;
    private final PatientBillService patientBills;
    private final com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage ipdPackages;

    @Autowired
    public RadiologyBillingService(JdbcTemplate jdbc, AuthorizationService auth, RadiologyPricing prices,
                                   AuditService audit,
                                   com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage ipdPackages,
                                   PatientBillService patientBills) {
        this.jdbc=jdbc;this.auth=auth;this.prices=prices;this.audit=audit;
        this.ipdPackages=ipdPackages;this.patientBills=patientBills;
    }

    public RadiologyBillingService(JdbcTemplate jdbc, AuthorizationService auth, RadiologyPricing prices,
                                   AuditService audit,
                                   com.hms.modules.ipdpackage.service.IpdPackageServiceCoverage ipdPackages) {
        this(jdbc, auth, prices, audit, ipdPackages, null);
    }

    private Map<String,Object> order(UUID id, boolean orderTrigger) {
        if (orderTrigger) auth.requireAnyPermission("RADIOLOGY_ORDER_CREATE", "PATIENT_BILL_CREATE");
        else auth.requireAnyRole("HOSPITAL_OWNER","HOSPITAL_ADMIN","RECEPTIONIST");
        UUID org=auth.requireOrganizationId(),branch=auth.requireBranchId();
        var rows=jdbc.queryForList("select o.*,p.name as procedure_name from radiology_orders o join radiology_procedures p on p.id=o.procedure_id and p.organization_id=o.organization_id where o.id=? and o.organization_id=? and o.branch_id=?",id,org,branch);
        if(rows.isEmpty()) throw new AuthorizationException("RADIOLOGY_ORDER_DENIED","Order unavailable in this branch");
        var row=rows.getFirst();
        if(!Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from patients where id=? and organization_id=? and branch_id=? and status='ACTIVE' and deceased_at is null",
                Integer.class,row.get("patient_id"),org,branch)))
            throw new AuthorizationException("RADIOLOGY_PATIENT_DENIED","Patient unavailable in this hospital");
        if(row.get("opd_visit_id")!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from opd_visits where id=? and organization_id=? and branch_id=? and patient_id=?",Integer.class,row.get("opd_visit_id"),org,branch,row.get("patient_id"))))
            throw new AuthorizationException("RADIOLOGY_VISIT_DENIED","Order visit does not match this branch and patient");
        if(row.get("admission_id")!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from admissions where id=? and organization_id=? and branch_id=? and patient_id=?",Integer.class,row.get("admission_id"),org,branch,row.get("patient_id"))))
            throw new AuthorizationException("RADIOLOGY_ADMISSION_DENIED","Order admission does not match this branch and patient");
        return rows.getFirst();
    }
    @Transactional(readOnly=true)
    public Object preview(UUID id) {
        var order=order(id, false);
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
        return createCharge(id, false, false);
    }

    public List<UUID> chargeIdForOrder(UUID id) {
        return jdbc.queryForList(
                "select id from patient_charges where radiology_order_id=? order by id",
                UUID.class, id);
    }

    public UUID billIdForOrder(UUID id) {
        return jdbc.query("""
                select distinct i.patient_bill_id
                from patient_bill_items i
                join patient_charges c on c.id=i.patient_charge_id
                where c.radiology_order_id=?
                order by i.patient_bill_id
                limit 1
                """, (rs, row) -> rs.getObject(1, UUID.class), id)
                .stream().findFirst().orElse(null);
    }

    public boolean hasCompletedStudy(UUID id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(select 1 from radiology_studies
                              where radiology_order_id=? and status='COMPLETED')
                """, Boolean.class, id));
    }

    @Transactional
    public PatientBillResponse billOrderAfterCreation(UUID id) {
        auth.requireAnyPermission("RADIOLOGY_ORDER_CREATE", "PATIENT_BILL_CREATE");
        Map<String,Object> charge = createCharge(id, true, true);
        if (charge == null) return null;
        Map<String,Object> order = order(id, true);
        return patientBills.createIssuedForRadiologyOrder(new PatientBillCreateRequest(
                (UUID) order.get("patient_id"),
                List.of((UUID) charge.get("id")),
                (UUID) order.get("opd_visit_id"),
                (UUID) order.get("admission_id"),
                null, null, null, null, null));
    }

    public void validateOrderRequest(UUID patientId, UUID opdVisitId, UUID admissionId, UUID procedureId) {
        patientBills.validateClinicalOrderAssociation(patientId, opdVisitId, admissionId);
        if (prices.resolve(auth.requireOrganizationId(), procedureId, auth.requireBranchId(), Instant.now()) == null) {
            throw new BusinessValidationException(
                    "RADIOLOGY_PRICING_PENDING", "No effective radiology price is available for this procedure");
        }
    }

    @Transactional
    public Map<String,Object> chargeAndBill(UUID id) {
        Map<String,Object> charge = charge(id);
        Map<String,Object> order = order(id, false);
        patientBills.createIssuedForRadiologyOrder(new PatientBillCreateRequest(
                (UUID) order.get("patient_id"),
                List.of((UUID) charge.get("id")),
                (UUID) order.get("opd_visit_id"),
                (UUID) order.get("admission_id"),
                null, null, null, null, null));
        return charge;
    }

    private Map<String,Object> createCharge(UUID id, boolean orderTrigger, boolean allowMissingPrice) {
        var order=order(id, orderTrigger);
        jdbc.queryForObject("select id from radiology_orders where id=? for update",UUID.class,id);
        order=order(id, orderTrigger);
        var existing=jdbc.queryForList("select * from patient_charges where radiology_order_id=?",id);
        if(!existing.isEmpty()) return existing.getFirst();
        if("CANCELLED".equals(order.get("status"))) throw new BusinessValidationException("RADIOLOGY_ORDER_CANCELLED","Cancelled orders cannot be charged");
        var price=prices.resolve((UUID)order.get("organization_id"),(UUID)order.get("procedure_id"),
                (UUID)order.get("branch_id"),Instant.now());
        if(price==null) {
            if(allowMissingPrice) return null;
            throw new BusinessValidationException("RADIOLOGY_PRICING_PENDING","Publish an applicable imaging price before billing");
        }
        var amount=ipdPackages.consume((UUID)order.get("admission_id"),"RADIOLOGY",id,
                (UUID)order.get("procedure_id"),price.price(),price.versionId())
                ? java.math.BigDecimal.ZERO : price.price();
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

    @Transactional(readOnly=true)
    public String billingStatus(UUID orderId) {
        UUID organizationId=auth.requireOrganizationId(), branchId=auth.requireBranchId();
        var rows=jdbc.queryForList("""
                select o.procedure_id,o.status,c.status as charge_status
                from radiology_orders o left join patient_charges c on c.radiology_order_id=o.id
                where o.id=? and o.organization_id=? and o.branch_id=?
                """, orderId, organizationId, branchId);
        if(rows.isEmpty()) throw new AuthorizationException("RADIOLOGY_ORDER_DENIED","Order unavailable in this branch");
        var row=rows.getFirst();
        if("CANCELLED".equals(row.get("status"))) return "CANCELLED";
        if(row.get("charge_status")!=null) return "BILLED".equals(row.get("charge_status")) ? "BILLED" : "PENDING_BILLING";
        return prices.resolve(organizationId,(UUID)row.get("procedure_id"),branchId,Instant.now())==null
                ? "PENDING_PRICING" : "PENDING_BILLING";
    }
}
