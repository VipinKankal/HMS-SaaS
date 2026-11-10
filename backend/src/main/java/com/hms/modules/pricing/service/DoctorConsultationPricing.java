package com.hms.modules.pricing.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Paired fees extend service_price_versions; effective status is derived, never activated by a read. */
@Service
public class DoctorConsultationPricing {
    public record FeeRow(UUID doctorId, UUID branchId, BigDecimal newFee, BigDecimal followUpFee,
                         Instant effectiveFrom, String reason, UUID baseVersionId) {}
    public record Batch(String mode, List<FeeRow> rows) {}
    public record Revision(List<UUID> versionIds, String method, BigDecimal value, String target, Instant effectiveFrom, String reason) {}
    public record RowResult(int row, FeeRow change, List<String> errors, BigDecimal previousNewFee,
                            BigDecimal previousFollowUpFee,long versionNumber) {
        public RowResult(int row,FeeRow change,List<String> errors) { this(row,change,errors,null,null,1); }
    }
    public record Preview(UUID operationId, boolean valid, List<RowResult> rows) {}
    public record Effective(UUID versionId, BigDecimal newFee, BigDecimal followUpFee, UUID branchId,
                            Instant effectiveFrom, long versionNumber) {}
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final com.hms.modules.audit.service.AuditService audit;
    private final DoctorFeeNotifications notifications;

    public DoctorConsultationPricing(JdbcTemplate jdbc, AuthorizationService auth,
            com.hms.modules.audit.service.AuditService audit, DoctorFeeNotifications notifications) {
        this.jdbc=jdbc; this.auth=auth; this.audit=audit; this.notifications=notifications;
    }

    private UUID owner() { auth.requireRole("HOSPITAL_OWNER"); return auth.requireOrganizationId(); }
    private static Timestamp ts(Instant instant) { return Timestamp.from(instant); }
    private void lock(UUID org, UUID doctor) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))", Object.class,
                "doctor-fee:"+org+":"+doctor);
    }

    public void requireDoctorBranch(UUID org, UUID doctor, UUID branch) {
        Integer count=jdbc.queryForObject("""
            select count(*) from doctor_profiles d join users u on u.id=d.user_id
            where d.id=? and u.organization_id=? and (?::uuid is null or exists
              (select 1 from user_branches ub join branches b on b.id=ub.branch_id
               where ub.user_id=u.id and ub.branch_id=? and ub.organization_id=?
                 and b.organization_id=? and ub.status='ACTIVE'))
            """,Integer.class,doctor,org,branch,branch,org,org);
        if (!Integer.valueOf(1).equals(count)) throw new AuthorizationException(
                "DOCTOR_BRANCH_ACCESS_DENIED","Doctor is not assigned to an authorized branch");
    }

    @Transactional(readOnly=true)
    public Effective resolve(UUID org, UUID doctor, UUID branch, Instant at) {
        requireDoctorBranch(org,doctor,branch);
        return jdbc.query("""
            select id,price,follow_up_price,branch_id,effective_from,version_number
            from service_price_versions where organization_id=? and service_kind='DOCTOR_FEE'
              and service_id=? and follow_up_price is not null and effective_from<=?
              and (branch_id=? or branch_id is null)
            order by case when branch_id is null then 1 else 0 end,effective_from desc,version_number desc limit 1
            """,(rs,n)->new Effective(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getBigDecimal(3),
                rs.getObject(4,UUID.class),rs.getTimestamp(5).toInstant(),rs.getLong(6)),org,doctor,ts(at),branch)
                .stream().findFirst().orElse(null);
    }

    private UUID latest(UUID org, UUID doctor, UUID branch) {
        return jdbc.query("""
            select id from service_price_versions where organization_id=? and service_id=?
            and service_kind='DOCTOR_FEE' and follow_up_price is not null
            and branch_id is not distinct from ?::uuid order by effective_from desc limit 1
            """,(rs,n)->rs.getObject(1,UUID.class),org,doctor,branch).stream().findFirst().orElse(null);
    }

    static boolean validMoney(BigDecimal value) {
        return value!=null && value.signum()>0 && value.stripTrailingZeros().scale()<=2 && value.precision()-value.scale()<=15;
    }

    private List<String> validate(UUID org, FeeRow row, String mode, Set<String> scopes) {
        List<String> errors=new ArrayList<>();
        if(row.doctorId()==null) errors.add("doctorId: required");
        else {
            try { requireDoctorBranch(org,row.doctorId(),row.branchId()); }
            catch(AuthorizationException ex) { errors.add("doctorId/branchId: unauthorized assignment"); }
            String scope=row.doctorId()+":"+row.branchId();
            if(!scopes.add(scope)) errors.add("doctorId: duplicate scope in this operation");
            UUID latest=latest(org,row.doctorId(),row.branchId());
            if("INITIAL".equals(mode) && latest!=null) errors.add("doctorId: scope already configured; use revision");
            if("REVISION".equals(mode) && latest==null) errors.add("doctorId: initial setup required");
            if(!Objects.equals(latest,row.baseVersionId())) errors.add("baseVersionId: stale preview; reload current version");
            if(row.effectiveFrom()!=null && latest!=null) {
                Instant previous=jdbc.queryForObject("select effective_from from service_price_versions where id=?",
                        Timestamp.class,latest).toInstant();
                if(!row.effectiveFrom().isAfter(previous)) errors.add("effectiveFrom: must be after the latest published version");
            }
        }
        if(!validMoney(row.newFee())) errors.add("newFee: enter a positive amount with at most 2 decimal places");
        if(!validMoney(row.followUpFee())) errors.add("followUpFee: enter a positive amount with at most 2 decimal places");
        if(row.effectiveFrom()==null) errors.add("effectiveFrom: required with an explicit timezone offset");
        if(row.reason()==null || row.reason().isBlank() || row.reason().length()>500) errors.add("reason: required, maximum 500 characters");
        return errors;
    }

    @Transactional
    public Preview preview(Batch request) {
        UUID org=owner();
        if(request==null || request.mode()==null || !List.of("INITIAL","REVISION","IMPORT").contains(request.mode())
                || request.rows()==null || request.rows().isEmpty() || request.rows().size()>500)
            throw new BusinessValidationException("FEE_BATCH_INVALID","Choose INITIAL, REVISION or IMPORT and 1–500 rows");
        Set<String> scopes=new HashSet<>(); List<RowResult> results=new ArrayList<>();
        for(int i=0;i<request.rows().size();i++) {
            FeeRow row=request.rows().get(i);
            List<String> errors=row==null?List.of("row: required"):validate(org,row,request.mode(),scopes);
            if(row!=null && row.baseVersionId()!=null && errors.isEmpty()) {
                var previous=jdbc.queryForMap("select price,follow_up_price,version_number from service_price_versions where id=? and organization_id=?",row.baseVersionId(),org);
                results.add(new RowResult(i+1,row,errors,(BigDecimal)previous.get("price"),(BigDecimal)previous.get("follow_up_price"),((Number)previous.get("version_number")).longValue()+1));
            } else results.add(new RowResult(i+1,row,errors));
        }
        if(results.stream().anyMatch(r->!r.errors().isEmpty())) return new Preview(null,false,results);
        UUID id=UUID.randomUUID();
        jdbc.update("insert into doctor_fee_operations(id,organization_id,actor_id,mode) values(?,?,?,?)",
                id,org,auth.currentUserId(),request.mode());
        for(RowResult result:results) {
            FeeRow r=result.change();
            jdbc.update("""
                insert into doctor_fee_operation_rows(operation_id,row_number,doctor_id,branch_id,new_fee,
                follow_up_fee,effective_from,reason,base_version_id) values(?,?,?,?,?,?,?,?,?)
                """,id,result.row(),r.doctorId(),r.branchId(),r.newFee(),r.followUpFee(),ts(r.effectiveFrom()),r.reason(),r.baseVersionId());
        }
        return new Preview(id,true,results);
    }

    @Transactional
    public Map<String,Object> publish(UUID id) {
        UUID org=owner();
        var operations=jdbc.queryForList("select * from doctor_fee_operations where id=? and organization_id=? and actor_id=? for update",
                id,org,auth.currentUserId());
        if(operations.isEmpty()) throw new AuthorizationException("FEE_PREVIEW_NOT_FOUND","Preview not found");
        var op=operations.getFirst();
        if(op.get("published_at")!=null) return Map.of("operationId",id,"published",true);
        if(((Timestamp)op.get("created_at")).toInstant().isBefore(Instant.now().minusSeconds(1800)))
            throw new BusinessValidationException("FEE_PREVIEW_EXPIRED","Preview expired; validate again");
        List<FeeRow> rows=jdbc.query("select * from doctor_fee_operation_rows where operation_id=? order by doctor_id,row_number",
            (rs,n)->new FeeRow(rs.getObject("doctor_id",UUID.class),rs.getObject("branch_id",UUID.class),
                rs.getBigDecimal("new_fee"),rs.getBigDecimal("follow_up_fee"),rs.getTimestamp("effective_from").toInstant(),
                rs.getString("reason"),rs.getObject("base_version_id",UUID.class)),id);
        Set<UUID> doctors=new TreeSet<>();
        for(FeeRow row:rows) doctors.add(row.doctorId());
        doctors.forEach(d->lock(org,d));
        Set<String> scopes=new HashSet<>();
        for(FeeRow row:rows) {
            var errors=validate(org,row,(String)op.get("mode"),scopes);
            if(!errors.isEmpty()) throw new BusinessValidationException("FEE_PREVIEW_STALE",String.join("; ",errors));
        }
        for(FeeRow row:rows) {
            Long next=jdbc.queryForObject("""
                select coalesce(max(version_number),0)+1 from service_price_versions where organization_id=?
                and service_id=? and branch_id is not distinct from ?::uuid and follow_up_price is not null
                """,Long.class,org,row.doctorId(),row.branchId());
            UUID version=UUID.randomUUID();
            jdbc.update("""
                insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,
                follow_up_price,currency_code,effective_from,status,change_reason,created_by,created_at,updated_at,
                version_number,operation_id,previous_price) values(?,?,?,'DOCTOR_FEE',?,?,?,'INR',?,'PUBLISHED',?,?,now(),now(),?,?,
                (select price from service_price_versions where id=?))
                """,version,org,row.branchId(),row.doctorId(),row.newFee(),row.followUpFee(),ts(row.effectiveFrom()),
                row.reason(),auth.currentUserId(),next,id,row.baseVersionId());
            audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("PRICING","DOCTOR_FEES_PUBLISHED",
                    "ServicePriceVersion",version).withOrganization(org));
        }
        jdbc.update("update doctor_fee_operations set published_at=now() where id=?",id);
        notifications.published(org,id,rows);
        return Map.of("operationId",id,"published",true,"count",rows.size());
    }

    @Transactional(readOnly=true)
    public Map<String,Object> catalog(UUID branch, String search, boolean pending, int page, int size) {
        UUID org=owner();
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("BRANCH_ACCESS_DENIED","Branch belongs to another hospital");
        var doctors=jdbc.queryForList("""
            select d.id as "doctorId",concat(u.first_name,' ',u.last_name) as "name",d.specialization,
            ub.branch_id as "branchId",b.name as "branchName" from doctor_profiles d join users u on u.id=d.user_id
            join user_branches ub on ub.user_id=u.id and ub.organization_id=u.organization_id and ub.status='ACTIVE'
            join branches b on b.id=ub.branch_id and b.organization_id=u.organization_id
            where u.organization_id=? and (?::uuid is null or ub.branch_id=?)
            and lower(concat(u.first_name,' ',u.last_name,' ',d.specialization)) like ? order by u.first_name,d.id,ub.branch_id
            """,org,branch,branch,"%"+(search==null?"":search.toLowerCase(Locale.ROOT))+"%");
        List<Map<String,Object>> result=new ArrayList<>();
        for(var doctor:doctors) {
            UUID d=(UUID)doctor.get("doctorId"), b=(UUID)doctor.get("branchId");
            Effective effective=resolve(org,d,b,Instant.now());
            doctor.put("pricingStatus",effective==null?"PENDING_FEE_SETUP":"CONFIGURED");
            doctor.put("effective",effective);
            doctor.put("centralBaseVersionId",latest(org,d,null));
            doctor.put("branchBaseVersionId",latest(org,d,b));
            if(!pending || effective==null) result.add(doctor);
        }
        int count=result.size(), limit=Math.max(1,Math.min(size,100)), start=(int)Math.min(count,(long)Math.max(0,page)*limit);
        return Map.of("items",result.subList(start,Math.min(count,start+limit)),"totalElements",count,"page",Math.max(0,page),"size",limit);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> history(UUID doctor, UUID branch, boolean upcoming, int page, int size) {
        return history(doctor,branch,upcoming,page,size,null,null,null,null);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> history(UUID doctor, UUID branch, boolean upcoming, int page, int size,
            String scope,String status,Instant from,Instant to) {
        UUID org=owner();
        return jdbc.queryForList("""
            select * from (
            select v.*,concat(u.first_name,' ',u.last_name) as doctor_name,b.name as branch_name,
            case when v.effective_from>now() then 'SCHEDULED'
             when exists(select 1 from service_price_versions n where n.organization_id=v.organization_id
              and n.service_id=v.service_id and n.branch_id is not distinct from v.branch_id
              and n.follow_up_price is not null and n.effective_from>v.effective_from and n.effective_from<=now())
             then 'SUPERSEDED' else 'ACTIVE' end as derived_status
            from service_price_versions v join doctor_profiles d on d.id=v.service_id join users u on u.id=d.user_id
            left join branches b on b.id=v.branch_id
            where v.organization_id=? and v.follow_up_price is not null
            and (?::uuid is null or v.service_id=?) and (?::uuid is null or v.branch_id=?)
            and (?=false or v.effective_from>now())
            ) fees where (?::varchar is null or (?='CENTRAL' and branch_id is null) or (?='BRANCH_OVERRIDE' and branch_id is not null))
            and (?::varchar is null or derived_status=?) and (?::timestamptz is null or effective_from>=?)
            and (?::timestamptz is null or effective_from<?) order by effective_from desc,id
            limit ? offset ?
            """,org,doctor,doctor,branch,branch,upcoming,scope,scope,scope,status,status,
                from==null?null:ts(from),from==null?null:ts(from),to==null?null:ts(to),to==null?null:ts(to),
                Math.max(1,Math.min(size,100)),(long)Math.max(0,page)*Math.max(1,Math.min(size,100)));
    }

    public static BigDecimal revise(BigDecimal current, String method, BigDecimal value) {
        if(current==null || value==null || value.signum()<0 || method==null) throw new BusinessValidationException("FEE_REVISION_INVALID","Revision method and nonnegative value required");
        BigDecimal result=switch(method) {
            case "PERCENT_INCREASE"->current.add(current.multiply(value).movePointLeft(2));
            case "PERCENT_DECREASE"->current.subtract(current.multiply(value).movePointLeft(2));
            case "FIXED_INCREASE"->current.add(value);
            case "FIXED_DECREASE"->current.subtract(value);
            case "EXACT"->value;
            default->throw new BusinessValidationException("FEE_REVISION_INVALID","Unknown revision method");
        };
        return result.setScale(2,RoundingMode.HALF_UP);
    }

    @Transactional
    public Preview revision(Revision request) {
        UUID org=owner();
        if(request==null || request.target()==null || request.versionIds()==null || request.versionIds().isEmpty() || request.versionIds().size()>500
                || !Set.of("BOTH","NEW","FOLLOW_UP").contains(request.target()))
            throw new BusinessValidationException("FEE_REVISION_INVALID","Select 1–500 records and a fee target");
        List<FeeRow> rows=new ArrayList<>();
        for(UUID id:request.versionIds()) {
            var found=jdbc.queryForList("select * from service_price_versions where id=? and organization_id=? and follow_up_price is not null",id,org);
            if(found.isEmpty()) throw new AuthorizationException("FEE_VERSION_ACCESS_DENIED","Fee version not found");
            var v=found.getFirst();
            BigDecimal newFee=(BigDecimal)v.get("price"), follow=(BigDecimal)v.get("follow_up_price");
            rows.add(new FeeRow((UUID)v.get("service_id"),(UUID)v.get("branch_id"),
                "FOLLOW_UP".equals(request.target())?newFee:revise(newFee,request.method(),request.value()),
                "NEW".equals(request.target())?follow:revise(follow,request.method(),request.value()),
                request.effectiveFrom(),request.reason(),id));
        }
        return preview(new Batch("REVISION",rows));
    }
}
