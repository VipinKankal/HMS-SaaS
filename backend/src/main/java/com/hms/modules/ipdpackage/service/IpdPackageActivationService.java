package com.hms.modules.ipdpackage.service;

import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class IpdPackageActivationService {
    public record Coverage(UUID packageId,UUID definitionVersionId,Boolean includesAdmissionFee,Boolean includesAccommodation,
                           String accommodationKind,UUID accommodationServiceId,Boolean upgradesAllowed,String approvalReference) {}
    public record Activation(UUID packageId,UUID clinicalConfirmationId,String authorizationReference,UUID idempotencyKey) {}
    public record Adjustment(String type,UUID replacementPackageId,UUID clinicalConfirmationId,String reason) {}
    private final JdbcTemplate jdbc;private final AuthorizationService auth;private final AuditService audit;
    private final IpdBillingService billing;private final IpdPricingService pricing;private final ObjectMapper json;
    private final com.hms.modules.ipd.service.IpdFinancialService finance;
    public IpdPackageActivationService(JdbcTemplate jdbc,AuthorizationService auth,AuditService audit,IpdBillingService billing,IpdPricingService pricing,ObjectMapper json,com.hms.modules.ipd.service.IpdFinancialService finance) {
        this.jdbc=jdbc;this.auth=auth;this.audit=audit;this.billing=billing;this.pricing=pricing;this.json=json;
        this.finance=finance;
    }
    private BusinessValidationException invalid(String message) {return new BusinessValidationException("IPD_PACKAGE_REVIEW_REQUIRED",message);}
    private void reason(String reason) {if(reason==null || reason.isBlank() || reason.length()>500) throw invalid("An authorization reference / reason is required (maximum 500 characters)");}
    private List<String> stringList(Object value) {
        if(!(value instanceof Iterable<?> items)) throw invalid("Package preview contains invalid posting blockers");
        List<String> result=new ArrayList<>();
        for(Object item:items) {
            if(!(item instanceof String text)) throw invalid("Package preview contains invalid posting blockers");
            result.add(text);
        }
        return result;
    }
    private Map<String,Object> objectMap(Object value) {
        if(!(value instanceof Map<?,?> source)) throw invalid("Package preview contains invalid data");
        Map<String,Object> result=new LinkedHashMap<>();
        for(var entry:source.entrySet()) {
            if(!(entry.getKey() instanceof String key)) throw invalid("Package preview contains invalid data");
            result.put(key,entry.getValue());
        }
        return result;
    }
    private Map<String,Object> catalog(UUID id,UUID branch) {
        var rows=jdbc.queryForList("""
            select p.*,v.id as definition_version_id,v.name,v.room_category,v.included_days
            from ipd_packages p join ipd_package_versions v on v.package_id=p.id and v.version_number=p.current_version
            where p.id=? and p.organization_id=? and p.branch_id=? and p.catalog_status='ACTIVE'
            """,id,auth.requireOrganizationId(),branch);
        if(rows.isEmpty()) throw invalid("Active package catalog is unavailable in this branch");
        return rows.getFirst();
    }
    @Transactional
    public Map<String,Object> coverage(Coverage request) {
        auth.requireRole("HOSPITAL_OWNER");reason(request.approvalReference());
        var packages=jdbc.queryForList("select branch_id from ipd_packages where id=? and organization_id=?",request.packageId(),auth.requireOrganizationId());
        if(packages.isEmpty()) throw invalid("Package is unavailable");
        UUID branch=(UUID)packages.getFirst().get("branch_id");var p=catalog(request.packageId(),branch);
        Object includedDays=p.get("included_days");
        if(!(includedDays instanceof Number days)||days.intValue()<1)
            throw invalid("Included days must be set on the package before coverage can be authorized");
        if(!Objects.equals(p.get("definition_version_id"),request.definitionVersionId())) throw invalid("Catalog definition changed; review the current version");
        if(request.includesAdmissionFee()==null || request.includesAccommodation()==null || request.upgradesAllowed()==null) throw invalid("Admission, accommodation and upgrade flags must be explicitly validated");
        if(request.includesAccommodation()) {
            if(p.get("room_category")==null || String.valueOf(p.get("room_category")).isBlank())
                throw invalid("Room category must be set when package coverage includes accommodation");
            if(!Set.of("IPD_WARD","IPD_ROOM").contains(request.accommodationKind()==null?"":request.accommodationKind())) throw invalid("Select a defined ward or room accommodation category");
            var items=jdbc.queryForList("select * from ipd_pricing_inventory where organization_id=? and branch_id=? and kind=? and service_id=?",auth.requireOrganizationId(),branch,request.accommodationKind(),request.accommodationServiceId());
            if(items.isEmpty() || !String.valueOf(p.get("room_category")).equalsIgnoreCase(String.valueOf(items.getFirst().get("category"))))
                throw invalid("Structured accommodation must match the explicitly configured package category");
        }
        UUID id=UUID.randomUUID();
        jdbc.update("""
            insert into ipd_package_coverage_versions(id,package_id,definition_version_id,start_policy,includes_admission_fee,includes_accommodation,
             accommodation_kind,accommodation_service_id,included_days,upgrades_allowed,approval_reference,actor_id,effective_from)
            values(?,?,?,'AUTHORIZED_ACTIVATION',?,?,?,?,?,?,?,?,now())
            """,id,request.packageId(),request.definitionVersionId(),request.includesAdmissionFee(),request.includesAccommodation(),request.accommodationKind(),request.accommodationServiceId(),p.get("included_days"),request.upgradesAllowed(),request.approvalReference(),auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","VALIDATE_PACKAGE_COVERAGE","IpdPackageCoverageVersion",id));
        return jdbc.queryForMap("select * from ipd_package_coverage_versions where id=?",id);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> coverages(UUID packageId) {
        auth.requireRole("HOSPITAL_OWNER");
        return jdbc.queryForList("select c.* from ipd_package_coverage_versions c join ipd_packages p on p.id=c.package_id where c.package_id=? and p.organization_id=? order by c.created_at desc",packageId,auth.requireOrganizationId());
    }
    @Transactional
    public Map<String,Object> clinical(UUID admission,UUID packageId,String reason) {
        auth.requireRole("DOCTOR");reason(reason);var a=billing.admission(admission,true);var p=catalog(packageId,(UUID)a.get("branch_id"));
        if(!Set.of("ADMITTED","DISCHARGED").contains(String.valueOf(a.get("status")))) throw invalid("Clinical eligibility confirmation requires an admitted or discharged stay");
        UUID id=UUID.randomUUID();
        jdbc.update("insert into ipd_package_clinical_confirmations(id,admission_id,package_id,definition_version_id,reason,actor_id) values(?,?,?,?,?,?)",id,admission,packageId,p.get("definition_version_id"),reason,auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","CONFIRM_PACKAGE_ELIGIBILITY","IpdPackageClinicalConfirmation",id));
        return jdbc.queryForMap("select * from ipd_package_clinical_confirmations where id=?",id);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> preview(UUID admission,UUID packageId) {
        return previewAt(admission,packageId,Instant.now());
    }
    private Map<String,Object> previewAt(UUID admission,UUID packageId,Instant now) {
        if(!auth.hasRole("HOSPITAL_OWNER")) auth.requireAnyPermission("IPD_PACKAGE_ACTIVATE","PATIENT_BILL_VIEW");
        var a=billing.admission(admission,false);var p=catalog(packageId,(UUID)a.get("branch_id"));
        var price=pricing.resolve(auth.requireOrganizationId(),"IPD_PACKAGE",packageId,(UUID)a.get("branch_id"),now);
        var coverage=jdbc.queryForList("select * from ipd_package_coverage_versions where package_id=? and definition_version_id=? and effective_from<=? order by effective_from desc,id limit 1",packageId,p.get("definition_version_id"),Timestamp.from(now));
        List<String> gaps=new ArrayList<>();
        if(price==null || !Objects.equals(price.definitionVersionId(),p.get("definition_version_id"))) gaps.add("CURRENT_DEFINITION_PUBLISHED_PRICE_REQUIRED");
        if(coverage.isEmpty()) gaps.add("STRUCTURED_COVERAGE_VALIDATION_REQUIRED");
        var result=new LinkedHashMap<String,Object>();result.put("package",p);result.put("price",price);result.put("coverage",coverage.isEmpty()?null:coverage.getFirst());
        result.put("includedServices",jdbc.queryForList("select service_type,service_id,service_name,quantity from ipd_package_version_services where package_version_id=? order by service_type,service_id",p.get("definition_version_id")));
        result.put("postingBlockers",gaps);result.put("coverageStartPolicy","AUTHORIZED_ACTIVATION");result.put("admissionFeePolicy","A fee incurred before activation remains separately billable; no retrospective absorption.");
        return result;
    }
    @Transactional
    public Map<String,Object> activate(UUID admission,Activation request) {
        auth.requirePermission("IPD_PACKAGE_ACTIVATE");reason(request.authorizationReference());
        var a=billing.admission(admission,true);
        if(request.idempotencyKey()==null) throw invalid("Activation idempotency key is required");
        var existing=jdbc.queryForList("select * from ipd_package_activations where admission_id=? and idempotency_key=?",admission,request.idempotencyKey());
        if(!existing.isEmpty()) {
            if(!Objects.equals(existing.getFirst().get("package_id"),request.packageId()) || !Objects.equals(existing.getFirst().get("clinical_confirmation_id"),request.clinicalConfirmationId())) throw invalid("Idempotency key belongs to a different activation");
            return existing.getFirst();
        }
        if(!"ADMITTED".equals(a.get("status")) || a.get("discharge_at")!=null) throw invalid("Package activation requires an open admission");
        if(Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from ipd_package_activations where admission_id=?)",Boolean.class,admission)))
            throw invalid("Existing package activation requires controlled cancellation or conversion; overlapping activation is forbidden");
        Instant at=Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        var preview=previewAt(admission,request.packageId(),at);
        List<String> blockers=stringList(preview.get("postingBlockers"));
        if(!blockers.isEmpty()) throw invalid(String.join("; ",blockers));
        var p=objectMap(preview.get("package"));var c=objectMap(preview.get("coverage"));var price=(IpdPricingService.Effective)preview.get("price");
        var admissionCurrencies=jdbc.queryForList("select currency_code from ipd_admission_pricing where admission_id=?",String.class,admission);
        if(!admissionCurrencies.isEmpty() && !price.currency().equals(admissionCurrencies.getFirst().trim())) throw invalid("Package currency differs from the admission's locked currency; an explicit conversion policy is required");
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from ipd_package_clinical_confirmations where id=? and admission_id=? and package_id=? and definition_version_id=?",Integer.class,request.clinicalConfirmationId(),admission,request.packageId(),p.get("definition_version_id")))) throw invalid("Doctor clinical eligibility confirmation is required for this exact package definition");
        IpdPricingService.Effective base=null;String category=null;
        if(Boolean.TRUE.equals(c.get("includes_accommodation"))) {
            base=pricing.resolve(auth.requireOrganizationId(),(String)c.get("accommodation_kind"),(UUID)c.get("accommodation_service_id"),(UUID)a.get("branch_id"),at);
            if(base==null || !base.currency().equals(price.currency())) throw invalid("Included accommodation requires a valid tariff in the package currency");
            category=(String)p.get("room_category");
        }
        UUID id=UUID.randomUUID();Instant end=at.plusSeconds(((Number)c.get("included_days")).longValue()*86400);
        jdbc.update("""
            insert into ipd_package_activations(id,organization_id,branch_id,admission_id,package_id,definition_version_id,coverage_version_id,
             price_version_id,amount,currency_code,activated_at,coverage_end,includes_admission_fee,includes_accommodation,accommodation_category,
             accommodation_tariff_version_id,accommodation_daily_tariff,upgrades_allowed,included_services,clinical_confirmation_id,actor_id,authorization_reference,idempotency_key)
            values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?::jsonb,?,?,?,?)
            """,id,a.get("organization_id"),a.get("branch_id"),admission,request.packageId(),p.get("definition_version_id"),c.get("id"),price.versionId(),price.amount(),price.currency(),Timestamp.from(at),Timestamp.from(end),
            c.get("includes_admission_fee"),c.get("includes_accommodation"),category,base==null?null:base.versionId(),base==null?null:base.amount(),c.get("upgrades_allowed"),json.writeValueAsString(preview.get("includedServices")),request.clinicalConfirmationId(),auth.currentUserId(),request.authorizationReference(),request.idempotencyKey());
        var saved=jdbc.queryForMap("select * from ipd_package_activations where id=?",id);
        billing.postPackageActivation(admission,saved);
        audit.record(AuditService.AuditEntry.of("IPD","ACTIVATE_PACKAGE","IpdPackageActivation",id).withOrganization(auth.requireOrganizationId()));
        return saved;
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> activations(UUID admission) {
        if(!auth.hasRole("HOSPITAL_OWNER")) auth.requireAnyPermission("IPD_PACKAGE_ACTIVATE","PATIENT_BILL_VIEW","RECEP_ADMISSION_VIEW");
        billing.admission(admission,false);return jdbc.queryForList("select * from ipd_package_activations where admission_id=? order by activated_at",admission);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> clinicalConfirmations(UUID admission) {
        if(!auth.hasRole("HOSPITAL_OWNER") && !auth.hasRole("DOCTOR")) auth.requirePermission("IPD_PACKAGE_ACTIVATE");
        billing.admission(admission,false);
        return jdbc.queryForList("select * from ipd_package_clinical_confirmations where admission_id=? order by confirmed_at desc",admission);
    }
    @Transactional
    public Map<String,Object> requestAdjustment(UUID admission,UUID activation,Adjustment request) {
        auth.requirePermission("PATIENT_BILL_CREATE");billing.admission(admission,true);reason(request.reason());
        if(!Set.of("CANCELLATION","CONVERSION").contains(request.type()==null?"":request.type())) throw invalid("Select cancellation or conversion");
        var activations=jdbc.queryForList("select package_id,activated_at from ipd_package_activations where id=? and admission_id=?",activation,admission);
        if(activations.isEmpty()) throw invalid("Activation unavailable");
        UUID expectedPackage="CONVERSION".equals(request.type())?request.replacementPackageId():(UUID)activations.getFirst().get("package_id");
        if("CONVERSION".equals(request.type()) && Objects.equals(expectedPackage,activations.getFirst().get("package_id"))) throw invalid("Replacement package must differ from the original package");
        if(expectedPackage==null || request.clinicalConfirmationId()==null || !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from ipd_package_clinical_confirmations where id=? and admission_id=? and package_id=? and confirmed_at>=?",Integer.class,request.clinicalConfirmationId(),admission,expectedPackage,activations.getFirst().get("activated_at")))) throw invalid("Fresh Doctor eligibility-change confirmation is required for the affected package");
        UUID id=UUID.randomUUID();
        jdbc.update("insert into ipd_package_adjustment_requests(id,activation_id,request_type,replacement_package_id,clinical_confirmation_id,reason,actor_id) values(?,?,?,?,?,?,?)",id,activation,request.type(),request.replacementPackageId(),request.clinicalConfirmationId(),request.reason(),auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","REQUEST_PACKAGE_"+request.type(),"IpdPackageAdjustmentRequest",id));
        return jdbc.queryForMap("select * from ipd_package_adjustment_requests where id=?",id);
    }
    @Transactional
    public Map<String,Object> reject(UUID admission,UUID request,String reason) {
        auth.requireRole("HOSPITAL_OWNER");billing.admission(admission,true);reason(reason);
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from ipd_package_adjustment_requests r join ipd_package_activations a on a.id=r.activation_id where r.id=? and a.admission_id=?",Integer.class,request,admission))) throw invalid("Adjustment request unavailable");
        if(Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from ipd_package_adjustment_decisions where request_id=? and decision='APPROVED')",Boolean.class,request))) throw invalid("Request has already been approved");
        jdbc.update("insert into ipd_package_adjustment_decisions(id,request_id,decision,reason,actor_id) values(?,?,'REJECTED',?,?) on conflict(request_id) do nothing",UUID.randomUUID(),request,reason,auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","REJECT_PACKAGE_ADJUSTMENT","IpdPackageAdjustmentRequest",request));
        return jdbc.queryForMap("select * from ipd_package_adjustment_decisions where request_id=?",request);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> adjustmentPreview(UUID admission,UUID request) {
        auth.requireRole("HOSPITAL_OWNER");billing.admission(admission,false);
        var rows=jdbc.queryForList("select r.* from ipd_package_adjustment_requests r join ipd_package_activations a on a.id=r.activation_id where r.id=? and a.admission_id=?",request,admission);
        if(rows.isEmpty()) throw invalid("Adjustment request unavailable");
        var r=rows.getFirst();
        if("CONVERSION".equals(r.get("request_type"))) throw invalid("Conversion posting is blocked: consumed-benefit treatment and replacement effective-time semantics require explicit approved configuration");
        return billing.cancellationPreview(admission,(UUID)r.get("activation_id"));
    }
    @Transactional
    public Map<String,Object> approve(UUID admission,UUID request,java.math.BigDecimal confirmedAdjustment,String reason) {
        auth.requireRole("HOSPITAL_OWNER");billing.admission(admission,true);reason(reason);
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from ipd_package_adjustment_requests r join ipd_package_activations a on a.id=r.activation_id where r.id=? and a.admission_id=?",Integer.class,request,admission))) throw invalid("Adjustment request unavailable");
        var decisions=jdbc.queryForList("select * from ipd_package_adjustment_decisions where request_id=?",request);
        if(!decisions.isEmpty()) {
            if(!"APPROVED".equals(decisions.getFirst().get("decision"))) throw invalid("Request has already been rejected");
            return decisions.getFirst();
        }
        var preview=adjustmentPreview(admission,request);var adjustment=(java.math.BigDecimal)preview.get("adjustment");
        if(confirmedAdjustment==null || adjustment.compareTo(confirmedAdjustment)!=0) throw invalid("Cancellation preview changed; review the current reconciliation before approval");
        var invoice=objectMap(preview.get("invoice"));
        if(adjustment.signum()!=0) finance.entry(admission,new com.hms.modules.ipd.service.IpdFinancialService.Entry(adjustment.signum()<0?"CREDIT_NOTE":"DEBIT_NOTE",adjustment.abs(),(UUID)invoice.get("id"),reason,"PACKAGE-CANCELLATION:"+request,request,null));
        UUID id=UUID.randomUUID();
        jdbc.update("insert into ipd_package_adjustment_decisions(id,request_id,decision,reason,actor_id) values(?,?,'APPROVED',?,?)",id,request,reason,auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","APPROVE_PACKAGE_CANCELLATION","IpdPackageAdjustmentRequest",request).withSnapshot(null,preview));
        return jdbc.queryForMap("select * from ipd_package_adjustment_decisions where id=?",id);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> adjustments(UUID admission) {
        if(!auth.hasRole("HOSPITAL_OWNER")) auth.requirePermission("PATIENT_BILL_VIEW");
        billing.admission(admission,false);
        return jdbc.queryForList("select r.*,d.decision,d.reason as decision_reason,d.created_at as decided_at from ipd_package_adjustment_requests r join ipd_package_activations a on a.id=r.activation_id left join ipd_package_adjustment_decisions d on d.request_id=r.id where a.admission_id=? order by r.created_at desc,r.id",admission);
    }
}
