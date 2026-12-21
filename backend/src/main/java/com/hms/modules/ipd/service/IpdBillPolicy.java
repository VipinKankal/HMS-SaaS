package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.modules.patientbilling.entity.PatientCharge;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;

@Service
public class IpdBillPolicy {
    public record TaxSnapshot(UUID id,String code,BigDecimal rate) {}
    private final JdbcTemplate jdbc; private final AuthorizationService auth;
    public IpdBillPolicy(JdbcTemplate jdbc,AuthorizationService auth) {this.jdbc=jdbc;this.auth=auth;}
    public boolean isIpdBill(UUID bill) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                    select 1
                    from patient_bill_items i
                    join patient_charges c on c.id=i.patient_charge_id
                    where i.patient_bill_id=?
                      and c.admission_id is not null
                      and c.laboratory_order_item_id is null
                      and c.radiology_order_id is null
                )
                """, Boolean.class, bill));
    }
    public void requirePaymentCurrency(UUID bill,String currency) {
        if(!isIpdBill(bill)) return;
        var currencies=jdbc.queryForList("""
            select distinct currency_code from (
             select p.currency_code from ipd_admission_pricing p join patient_charges c on c.admission_id=p.admission_id
              join patient_bill_items i on i.patient_charge_id=c.id where i.patient_bill_id=?
             union all select p.currency_code from ipd_package_activations p join ipd_charge_sources s on s.source_key=concat('PACKAGE:',p.id)
              and s.admission_id=p.admission_id join patient_bill_items i on i.patient_charge_id=s.patient_charge_id where i.patient_bill_id=?
            ) locked
            """,String.class,bill,bill);
        if(currencies.size()!=1 || currency==null || !currency.equals(currencies.getFirst().trim()))
            throw new BusinessValidationException("IPD_PAYMENT_CURRENCY_MISMATCH","Payment currency must match the admission's immutable financial snapshots; no automatic currency conversion is permitted");
    }
    public void lock(PatientBillCreateRequest request) {
        if(request.admissionId()!=null) jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"ipd-bill:"+request.admissionId());
    }
    public void validate(List<PatientCharge> charges,PatientBillCreateRequest request,BigDecimal discount) {
        if(charges.stream().noneMatch(c->c.getAdmissionId()!=null)) return;
        if(request.admissionId()==null || charges.stream().anyMatch(c->!request.admissionId().equals(c.getAdmissionId())
            || !auth.requireBranchId().equals(c.getBranchId()))) throw new AuthorizationException("IPD_BILL_SCOPE_INVALID","All IPD charges must match the selected admission and your branch");
        if(discount.signum()>0) {
            auth.requireRole("HOSPITAL_OWNER");
            if(request.discountDescription()==null || request.discountDescription().isBlank()) throw new BusinessValidationException("IPD_DISCOUNT_REASON_REQUIRED","Owner discount approval requires an audit reason");
        }
        if(request.taxRate()!=null && request.taxRate().signum()!=0) throw new BusinessValidationException("IPD_TAX_OVERRIDE_FORBIDDEN","IPD tax uses verified service-wise versions, not a client-supplied rate");
    }
    public TaxSnapshot tax(PatientCharge charge) {
        var records=jdbc.query("""
            select id,tax_code,rate from ipd_tax_versions where organization_id=? and service_id=?
            and (branch_id=? or branch_id is null) and effective_from<=?
            and service_kind=?
            order by case when branch_id is null then 1 else 0 end,effective_from desc limit 1
            """,(rs,n)->new TaxSnapshot(rs.getObject(1,UUID.class),rs.getString(2),rs.getBigDecimal(3)),charge.getOrganizationId(),charge.getServiceId(),charge.getBranchId(),Timestamp.from(charge.getChargeDate()),charge.getRadiologyOrderId()==null?"BILLING_SERVICE":"RADIOLOGY_PROCEDURE");
        return records.isEmpty() ? null : records.getFirst();
    }
}
