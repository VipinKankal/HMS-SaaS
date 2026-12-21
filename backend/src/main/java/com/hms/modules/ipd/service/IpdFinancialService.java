package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Append-only deposits and notes. Deposits are liabilities until applied as one normal bill payment. */
@Service
public class IpdFinancialService {
    public record Entry(String type,BigDecimal amount,UUID billId,String reason,String reference,UUID idempotencyKey,UUID paymentMethodId) {}
    public record Tax(UUID serviceId,UUID branchId,BigDecimal rate,String taxCode,String verifiedReference,Instant effectiveFrom) {}
    public record Payer(String payerType,String authorizationReference,BigDecimal approvedAmount,BigDecimal copay,String claimStatus,String reason) {}
    private final JdbcTemplate jdbc; private final AuthorizationService auth; private final AuditService audit;
    private final IpdBillingService billing; private final PatientPaymentService payments;
    public IpdFinancialService(JdbcTemplate jdbc,AuthorizationService auth,AuditService audit,IpdBillingService billing,PatientPaymentService payments) {
        this.jdbc=jdbc;this.auth=auth;this.audit=audit;this.billing=billing;this.payments=payments;
    }
    private BusinessValidationException invalid(String message) {return new BusinessValidationException("IPD_FINANCE_INVALID",message);}
    private void amount(BigDecimal value) {
        if(value==null || value.signum()<0 || value.stripTrailingZeros().scale()>4 || value.precision()-value.scale()>15) throw invalid("Invalid monetary amount");
    }
    private void reason(String value) {if(value==null || value.isBlank() || value.length()>500) throw invalid("Reason is required (maximum 500 characters)");}
    private BigDecimal available(UUID admission) {
        return jdbc.queryForObject("""
            select coalesce(sum(case when entry_type='DEPOSIT' then amount when entry_type in ('DEPOSIT_APPLIED','DEPOSIT_REFUND') then -amount else 0 end),0)
            from ipd_financial_entries where admission_id=?
            """,BigDecimal.class,admission);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> ledger(UUID admission) {
        if(!auth.hasRole("HOSPITAL_OWNER")) auth.requireAnyPermission("PATIENT_BILL_VIEW","PATIENT_PAYMENT_VIEW");
        billing.admission(admission,false);
        var result=new LinkedHashMap<String,Object>();
        result.put("items",jdbc.queryForList("select * from ipd_financial_entries where admission_id=? order by created_at,id",admission));
        result.put("unappliedDeposit",available(admission));
        var requirement=jdbc.queryForList("select * from ipd_admission_deposit_requirements where admission_id=?",admission);
        result.put("depositRequirement",requirement.isEmpty()?null:requirement.getFirst());
        result.put("payments",jdbc.queryForList("""
            select p.id,p.patient_bill_id,p.amount,p.currency_code,p.status,p.paid_at,p.reference_number,m.name as payment_method
            from patient_payments p join patient_bills b on b.id=p.patient_bill_id left join payment_methods m on m.id=p.payment_method_id
            where exists(select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id where i.patient_bill_id=b.id and c.admission_id=?) order by p.paid_at,p.id
            """,admission));
        result.put("refunds",jdbc.queryForList("""
            select r.id,r.patient_payment_id,r.amount,r.status,r.reason,r.approved_by,r.processed_at
            from patient_refunds r join patient_payments p on p.id=r.patient_payment_id
            where exists(select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id where i.patient_bill_id=p.patient_bill_id and c.admission_id=?) order by r.created_at,r.id
            """,admission));
        return result;
    }
    @Transactional
    public Map<String,Object> entry(UUID admission,Entry entry) {
        if(entry==null || entry.type()==null || !Set.of("DEPOSIT","DEPOSIT_APPLIED","DEPOSIT_REFUND","CREDIT_NOTE","DEBIT_NOTE","FINANCIAL_EXCEPTION").contains(entry.type())) throw invalid("Unknown entry type");
        if(Set.of("CREDIT_NOTE","DEBIT_NOTE","FINANCIAL_EXCEPTION").contains(entry.type())) auth.requireRole("HOSPITAL_OWNER");
        else if("DEPOSIT_REFUND".equals(entry.type())) {auth.requirePermission("PATIENT_REFUND_NON_CONSULTATION_APPROVE");auth.requirePermission("PATIENT_REFUND_NON_CONSULTATION_PROCESS");}
        else auth.requirePermission("PATIENT_PAYMENT_CREATE");
        var a=billing.admission(admission,true);
        amount(entry.amount());reason(entry.reason());
        if(entry.idempotencyKey()==null || (entry.reference()!=null && entry.reference().length()>150)) throw invalid("Idempotency key and valid reference are required");
        if(Set.of("DEPOSIT","DEPOSIT_REFUND").contains(entry.type()) && (entry.reference()==null || entry.reference().isBlank())) throw invalid("Deposit collections and refunds require a receipt or transaction reference");
        var old=jdbc.queryForList("select * from ipd_financial_entries where admission_id=? and idempotency_key=?",admission,entry.idempotencyKey());
        if(!old.isEmpty()) {
            var stored=old.getFirst();
            if(!entry.type().equals(stored.get("entry_type")) || entry.amount().compareTo((BigDecimal)stored.get("amount"))!=0
                || !Objects.equals(entry.billId(),stored.get("patient_bill_id")) || !entry.reason().equals(stored.get("reason")))
                throw invalid("Idempotency key was used for a different entry");
            return stored;
        }
        if(!"FINANCIAL_EXCEPTION".equals(entry.type()) && entry.amount().signum()==0) throw invalid("Positive amount is required");
        String currency=jdbc.queryForObject("select currency_code from organizations where id=?",String.class,a.get("organization_id")).trim();
        var lockedCurrencies=jdbc.queryForList("select currency_code from ipd_admission_pricing where admission_id=? union select currency_code from ipd_admission_deposit_requirements where admission_id=? union select currency_code from ipd_financial_entries where admission_id=?",String.class,admission,admission,admission);
        if(lockedCurrencies.size()>1) throw invalid("Admission financial records contain inconsistent currencies; reconciliation is required");
        if(!lockedCurrencies.isEmpty()) currency=lockedCurrencies.getFirst().trim();
        Map<String,Object> bill=null;
        if(entry.billId()!=null) {
            var found=jdbc.queryForList("""
                select b.* from patient_bills b where b.id=? and b.organization_id=? and b.branch_id=? and b.patient_id=?
                 and exists(select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id where i.patient_bill_id=b.id and c.admission_id=?) for update
                """,entry.billId(),a.get("organization_id"),a.get("branch_id"),a.get("patient_id"),admission);
            if(found.isEmpty() || !"ISSUED".equals(found.getFirst().get("status"))) throw invalid("An issued invoice for this admission is required");
            bill=found.getFirst();
        }
        if(Set.of("DEPOSIT_APPLIED","CREDIT_NOTE","DEBIT_NOTE").contains(entry.type()) && bill==null) throw invalid("Invoice is required for this entry");
        if(Set.of("DEPOSIT_APPLIED","DEPOSIT_REFUND").contains(entry.type()) && entry.amount().compareTo(available(admission))>0) throw invalid("Amount exceeds unapplied deposit");
        String reference=entry.reference();
        if("DEPOSIT_APPLIED".equals(entry.type())) {
            if(entry.paymentMethodId()==null) throw invalid("Deposit payment method is required");
            var payment=payments.create(entry.billId(),new PatientPaymentRequest(entry.paymentMethodId(),entry.amount(),currency,"IPD-DEPOSIT-"+entry.idempotencyKey()));
            reference=payment.id().toString();
        }
        if(Set.of("CREDIT_NOTE","DEBIT_NOTE").contains(entry.type())) {
            if(bill==null) throw invalid("Invoice is required for this entry");
            BigDecimal balance=(BigDecimal)bill.get("outstanding_amount");
            BigDecimal priorCredits=jdbc.queryForObject("select coalesce(sum(case when entry_type='CREDIT_NOTE' then amount when entry_type='DEBIT_NOTE' then -amount else 0 end),0) from ipd_financial_entries where patient_bill_id=?",BigDecimal.class,entry.billId());
            if("CREDIT_NOTE".equals(entry.type()) && entry.amount().compareTo(((BigDecimal)bill.get("grand_total")).subtract(priorCredits))>0) throw invalid("Credit exceeds the adjusted issued amount");
            BigDecimal next="CREDIT_NOTE".equals(entry.type())?balance.subtract(entry.amount()):balance.add(entry.amount());
            // Outstanding is a payment projection. Issued gross, tax, discount and grand total remain intact.
            jdbc.update("update patient_bills set outstanding_amount=?,updated_at=now() where id=?",next,entry.billId());
            jdbc.update("""
                insert into patient_adjustments(id,patient_bill_id,adjustment_type,amount,reason,approved_by,created_by,created_at,updated_at)
                values(?,?,?,?,?,?,?,now(),now())
                """,UUID.randomUUID(),entry.billId(),entry.type(),entry.amount(),entry.reason(),auth.currentUserId(),auth.currentUserId());
        }
        UUID id=UUID.randomUUID();
        UUID actorId=auth.currentUserId();
        String actorName=jdbc.queryForObject("""
            select coalesce(nullif(trim(concat_ws(' ',first_name,middle_name,last_name)),''),email)
            from users where id=?
            """,String.class,actorId);
        String actorRole=String.join(", ",auth.currentUser().roles().stream().sorted().toList());
        if(actorName==null || actorName.isBlank() || actorName.length()>200
                || actorRole.isBlank() || actorRole.length()>500)
            throw invalid("Authenticated employee identity could not be resolved");
        jdbc.update("""
            insert into ipd_financial_entries(id,admission_id,patient_bill_id,entry_type,amount,currency_code,reason,reference,idempotency_key,actor_id,actor_name,actor_role)
            values(?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,admission,entry.billId(),entry.type(),entry.amount(),currency,entry.reason(),reference,entry.idempotencyKey(),actorId,actorName,actorRole);
        audit.record(AuditService.AuditEntry.of("IPD",entry.type(),"IpdFinancialEntry",id).withOrganization((UUID)a.get("organization_id")));
        return jdbc.queryForMap("select * from ipd_financial_entries where id=?",id);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> taxes(UUID branch) {
        auth.requireRole("HOSPITAL_OWNER");UUID org=auth.requireOrganizationId();
        return jdbc.queryForList("select t.*,coalesce(s.name,r.name) as service_name from ipd_tax_versions t left join service_masters s on s.id=t.service_id and t.service_kind='BILLING_SERVICE' left join radiology_procedures r on r.id=t.service_id and t.service_kind='RADIOLOGY_PROCEDURE' where t.organization_id=? and (?::uuid is null or t.branch_id=? or t.branch_id is null) order by t.effective_from desc",org,branch,branch);
    }
    @Transactional
    public Map<String,Object> tax(Tax tax) {
        auth.requireRole("HOSPITAL_OWNER");UUID org=auth.requireOrganizationId();amount(tax.rate());reason(tax.verifiedReference());
        if(tax.rate().compareTo(BigDecimal.valueOf(100))>0 || tax.effectiveFrom()==null || tax.effectiveFrom().isBefore(Instant.now().minusSeconds(60))
            || tax.taxCode()==null || tax.taxCode().isBlank() || tax.taxCode().length()>50) throw invalid("Tax requires a valid code, explicit rate and current/future effective date");
        var services=jdbc.queryForList("select branch_id,'BILLING_SERVICE' as kind from service_masters where id=? and organization_id=? union all select null,'RADIOLOGY_PROCEDURE' from radiology_procedures where id=? and organization_id=?",tax.serviceId(),org,tax.serviceId(),org);
        if(services.size()!=1) throw invalid("Select an unambiguous service catalog identity in your hospital");
        var s=services.getFirst();
        if(s.get("branch_id")!=null && tax.branchId()!=null && !tax.branchId().equals(s.get("branch_id"))) throw invalid("Tax branch must match its service");
        if(tax.branchId()!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,tax.branchId(),org))) throw invalid("Tax branch is outside your hospital");
        UUID id=UUID.randomUUID();
        jdbc.update("insert into ipd_tax_versions(id,organization_id,branch_id,service_id,rate,tax_code,verified_reference,effective_from,actor_id,service_kind) values(?,?,?,?,?,?,?,?,?,?)",id,org,tax.branchId(),tax.serviceId(),tax.rate(),tax.taxCode(),tax.verifiedReference(),Timestamp.from(tax.effectiveFrom()),auth.currentUserId(),s.get("kind"));
        audit.record(AuditService.AuditEntry.of("IPD","PUBLISH_TAX","IpdTaxVersion",id).withOrganization(org));
        return jdbc.queryForMap("select * from ipd_tax_versions where id=?",id);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> payers(UUID admission) {
        if(!auth.hasRole("HOSPITAL_OWNER")) auth.requireAnyPermission("PATIENT_BILL_VIEW","RECEP_ADMISSION_VIEW");billing.admission(admission,false);
        var history=jdbc.queryForList("select * from ipd_payer_versions where admission_id=? order by created_at desc,id",admission);
        BigDecimal total=jdbc.queryForObject("""
            select coalesce(sum(b.grand_total),0) from patient_bills b where b.status='ISSUED' and exists
            (select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id where i.patient_bill_id=b.id and c.admission_id=?)
            """,BigDecimal.class,admission);
        BigDecimal notes=jdbc.queryForObject("select coalesce(sum(case when entry_type='DEBIT_NOTE' then amount when entry_type='CREDIT_NOTE' then -amount else 0 end),0) from ipd_financial_entries where admission_id=?",BigDecimal.class,admission);
        total=total.add(notes).max(BigDecimal.ZERO);
        for(var version:history) {
            boolean approved=Set.of("APPROVED","PAID").contains(String.valueOf(version.get("claim_status")));
            BigDecimal insurer=approved?((BigDecimal)version.get("approved_amount")).subtract((BigDecimal)version.get("copay")).min(total):BigDecimal.ZERO;
            version.put("current_invoice_total",total);version.put("approved_insurer_responsibility",insurer);
            version.put("current_patient_responsibility",total.subtract(insurer));
            version.put("reported_outstanding_claim","PAID".equals(version.get("claim_status"))?BigDecimal.ZERO:insurer);
        }
        return history;
    }
    @Transactional
    public Map<String,Object> payer(UUID admission,Payer payer) {
        auth.requireRole("HOSPITAL_OWNER");billing.admission(admission,true);amount(payer.approvedAmount());amount(payer.copay());reason(payer.reason());
        if(!Set.of("SELF","INSURANCE","TPA","CASHLESS").contains(payer.payerType()==null?"":payer.payerType()) || !Set.of("PENDING","APPROVED","REJECTED","PAID").contains(payer.claimStatus()==null?"":payer.claimStatus())
            || payer.copay().compareTo(payer.approvedAmount())>0) throw invalid("Invalid payer or co-pay");
        if(Set.of("PENDING","REJECTED").contains(payer.claimStatus()) && payer.approvedAmount().signum()>0) throw invalid("Pending or rejected claims cannot carry approved amounts");
        if("SELF".equals(payer.payerType()) && (payer.approvedAmount().signum()!=0 || payer.copay().signum()!=0)) throw invalid("Self-pay cannot carry insurer coverage or co-pay");
        if(Set.of("APPROVED","PAID").contains(payer.claimStatus()) && (payer.authorizationReference()==null || payer.authorizationReference().isBlank() || payer.authorizationReference().length()>150)) throw invalid("Approved coverage requires authorization reference");
        UUID id=UUID.randomUUID();
        jdbc.update("insert into ipd_payer_versions(id,admission_id,payer_type,authorization_reference,approved_amount,copay,claim_status,reason,actor_id) values(?,?,?,?,?,?,?,?,?)",id,admission,payer.payerType(),payer.authorizationReference(),payer.approvedAmount(),payer.copay(),payer.claimStatus(),payer.reason(),auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","PAYER_AUTHORIZATION","IpdPayerVersion",id));
        return jdbc.queryForMap("select * from ipd_payer_versions where id=?",id);
    }
}
