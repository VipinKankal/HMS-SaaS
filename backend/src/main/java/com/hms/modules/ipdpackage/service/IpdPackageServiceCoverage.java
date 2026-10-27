package com.hms.modules.ipdpackage.service;

import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.service.IpdBillingService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Service
public class IpdPackageServiceCoverage {
    public record Delivery(String serviceType,UUID sourceId,Instant performedAt,String confirmationReference) {}
    private final JdbcTemplate jdbc;private final AuthorizationService auth;private final IpdBillingService billing;private final AuditService audit;
    public IpdPackageServiceCoverage(JdbcTemplate jdbc,AuthorizationService auth,IpdBillingService billing,AuditService audit) {this.jdbc=jdbc;this.auth=auth;this.billing=billing;this.audit=audit;}
    private BusinessValidationException invalid(String message) {return new BusinessValidationException("IPD_PACKAGE_SERVICE_REVIEW_REQUIRED",message);}
    @Transactional
    public Map<String,Object> confirm(UUID admission,Delivery request) {
        if("LAB".equals(request.serviceType())) auth.requireAnyRole("DOCTOR","LAB_STAFF","LAB_TECHNICIAN");
        else if("RADIOLOGY".equals(request.serviceType())) auth.requireAnyRole("DOCTOR","RADIOLOGIST","RADIOLOGY_STAFF","RADIOLOGY_TECHNICIAN");
        else throw invalid("Select LAB or RADIOLOGY");
        var a=billing.admission(admission,true);
        if(request.performedAt()==null || request.performedAt().isAfter(Instant.now()) || request.performedAt().isBefore(((Timestamp)a.get("admitted_at")).toInstant())
            || (a.get("discharge_at") instanceof Timestamp discharged && request.performedAt().isAfter(discharged.toInstant()))
            || request.confirmationReference()==null || request.confirmationReference().isBlank() || request.confirmationReference().length()>500) throw invalid("Clinical performance timestamp and confirmation reference are required");
        String sql="LAB".equals(request.serviceType())?"""
            select i.lab_test_master_id as service_id from lab_order_items i join lab_orders o on o.id=i.lab_order_id
            where i.id=? and o.admission_id=? and o.organization_id=? and o.branch_id=? and o.patient_id=?
            and i.status<>'CANCELLED' and o.status<>'CANCELLED'
            """:"""
            select procedure_id as service_id from radiology_orders where id=? and admission_id=? and organization_id=? and branch_id=? and patient_id=? and status<>'CANCELLED'
            """;
        var records=jdbc.queryForList(sql,request.sourceId(),admission,a.get("organization_id"),a.get("branch_id"),a.get("patient_id"));
        if(records.isEmpty()) throw invalid("Clinical source is unavailable for this admission");
        String key=request.serviceType()+":"+request.sourceId();
        var existing=jdbc.queryForList("select * from ipd_package_service_deliveries where source_key=?",key);
        if(!existing.isEmpty()) {
            if(!((Timestamp)existing.getFirst().get("performed_at")).toInstant().equals(request.performedAt())) throw invalid("Performance evidence is immutable; an explicit clinical correction review is required");
            return existing.getFirst();
        }
        jdbc.update("insert into ipd_package_service_deliveries(source_key,admission_id,service_type,service_id,performed_at,confirmation_reference,actor_id) values(?,?,?,?,?,?,?)",key,admission,request.serviceType(),records.getFirst().get("service_id"),Timestamp.from(request.performedAt()),request.confirmationReference(),auth.currentUserId());
        audit.record(AuditService.AuditEntry.of("IPD","CONFIRM_PACKAGE_SERVICE_DELIVERY","Admission",admission));
        return jdbc.queryForMap("select * from ipd_package_service_deliveries where source_key=?",key);
    }
    @Transactional
    public boolean consume(UUID admission,String type,UUID source,UUID service,BigDecimal lockedRate,UUID tariffVersion) {
        if(admission==null) return false;
        billing.admission(admission,true);
        if(!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from ipd_package_activations where admission_id=?)",Boolean.class,admission))) return false;
        String key=type+":"+source;
        if(Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from ipd_package_consumption where source_key=?)",Boolean.class,key))) return true;
        var evidence=jdbc.queryForList("select * from ipd_package_service_deliveries where source_key=? and admission_id=? and service_id=?",key,admission,service);
        if(evidence.isEmpty()) throw invalid("Clinical performance evidence is required to distinguish pre-activation services from covered services");
        var delivered=evidence.getFirst();var at=delivered.get("performed_at");
        var packages=jdbc.queryForList("""
            select a.*,s.quantity from ipd_package_activations a
            cross join lateral jsonb_to_recordset(a.included_services) as s(service_type text,service_id uuid,quantity integer,service_name text)
            where a.admission_id=? and a.activated_at<=? and a.coverage_end>? and s.service_type=? and s.service_id=?
            """,admission,at,at,type,service);
        if(packages.isEmpty()) return false;
        var p=packages.getFirst();
        var cancellation=jdbc.queryForList("select d.created_at from ipd_package_adjustment_requests r join ipd_package_adjustment_decisions d on d.request_id=r.id where r.activation_id=? and d.decision='APPROVED'",p.get("id"));
        if(!cancellation.isEmpty()) {
            if(!((Timestamp)at).toInstant().isBefore(((Timestamp)cancellation.getFirst().get("created_at")).toInstant())) return false;
            throw invalid("A cancellation has already been financially reconciled; newly documented historical services require a separate adjustment review");
        }
        Integer used=jdbc.queryForObject("select coalesce(sum(quantity),0)::int from ipd_package_consumption where activation_id=? and service_type=? and service_id=?",Integer.class,p.get("id"),type,service);
        if(used>=((Number)p.get("quantity")).intValue()) return false;
        if(lockedRate==null || lockedRate.signum()<0 || tariffVersion==null) throw invalid("Historical item tariff snapshot is required for package reconciliation");
        if(!Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from service_price_versions where id=? and organization_id=? and service_id=? and service_kind=? and coalesce(selling_price,price)=?",Integer.class,
            tariffVersion,auth.requireOrganizationId(),service,"LAB".equals(type)?"LAB_TEST":"RADIOLOGY_PROCEDURE",lockedRate))) throw invalid("Historical service tariff version does not match the delivered service and amount");
        jdbc.update("insert into ipd_package_consumption(id,activation_id,source_key,service_type,service_id,performed_at,quantity,locked_unit_tariff,tariff_version_id) values(?,?,?,?,?,?,1,?,?)",UUID.randomUUID(),p.get("id"),key,type,service,at,lockedRate,tariffVersion);
        audit.record(AuditService.AuditEntry.of("IPD","CONSUME_PACKAGE_SERVICE","IpdPackageActivation",(UUID)p.get("id")));
        return true;
    }
}
