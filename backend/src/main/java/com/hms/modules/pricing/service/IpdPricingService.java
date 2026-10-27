package com.hms.modules.pricing.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Append-only IPD versions share the existing authoritative service price history. */
@Service
public class IpdPricingService {
    public static final Set<String> KINDS=Set.of("IPD_ADMISSION","IPD_WARD","IPD_ROOM","IPD_BED","IPD_PACKAGE","IPD_DEPOSIT");
    public record Row(String kind, UUID serviceId, UUID branchId, BigDecimal price, Instant effectiveFrom,
                      String reason, UUID baseVersionId, UUID definitionVersionId) {}
    public record Batch(String mode, List<Row> rows) {}
    public record Adjustment(String kind, UUID serviceId, UUID branchId, String action, BigDecimal value,
                             Instant effectiveFrom, String reason, UUID baseVersionId, UUID definitionVersionId) {}
    public record Result(Row change, BigDecimal oldPrice, List<String> errors) {}
    public record Preview(UUID operationId, boolean valid, List<Result> rows) {}
    public record Effective(UUID versionId, BigDecimal amount, String currency, UUID scopeBranchId,
                            Instant effectiveFrom, String kind, UUID serviceId, UUID definitionVersionId) {}
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final com.hms.modules.ipd.service.IpdBillingIdentities identities;
    public IpdPricingService(JdbcTemplate jdbc, AuthorizationService auth, AuditService audit,com.hms.modules.ipd.service.IpdBillingIdentities identities) {
        this.jdbc=jdbc; this.auth=auth; this.audit=audit;
        this.identities=identities;
    }
    private UUID owner() { auth.requireRole("HOSPITAL_OWNER"); return auth.requireOrganizationId(); }
    public void branch(UUID org, UUID branch) {
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject(
            "select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("IPD_BRANCH_ACCESS_DENIED","Branch is unavailable in your hospital");
    }
    private Map<String,Object> inventory(UUID org,String kind,UUID service,UUID branch) {
        if(!KINDS.contains(kind==null?"":kind)) throw invalid("Unsupported IPD price kind");
        branch(org,branch);
        var records=jdbc.queryForList("select * from ipd_pricing_inventory where organization_id=? and kind=? and service_id=?",org,kind,service);
        if(records.isEmpty()) throw new AuthorizationException("IPD_INVENTORY_ACCESS_DENIED","Inventory is unavailable in your hospital");
        var item=records.getFirst();
        if(branch!=null && item.get("branch_id")!=null && !branch.equals(item.get("branch_id")))
            throw new AuthorizationException("IPD_BRANCH_ACCESS_DENIED","Inventory belongs to a different branch");
        return item;
    }
    private BusinessValidationException invalid(String message) { return new BusinessValidationException("IPD_PRICING_INVALID",message); }
    static boolean money(BigDecimal amount) {
        return amount!=null && amount.signum()>=0 && amount.stripTrailingZeros().scale()<=4 && amount.precision()-amount.scale()<=15;
    }
    private Map<String,Object> latest(UUID org,Row row) {
        return jdbc.queryForList("""
            select id,price,effective_from from service_price_versions where organization_id=? and service_kind=?
            and service_id=? and branch_id is not distinct from ?::uuid and ipd_pricing
            order by version_number desc limit 1
            """,org,row.kind(),row.serviceId(),row.branchId()).stream().findFirst().orElse(Map.of());
    }
    private Result validate(UUID org,Row row,String mode,Set<String> unique) {
        List<String> errors=new ArrayList<>();
        if(row==null) return new Result(null,null,List.of("Row is required"));
        Map<String,Object> item;
        try { item=inventory(org,row.kind(),row.serviceId(),row.branchId()); }
        catch(AuthorizationException | BusinessValidationException ex) { return new Result(row,null,List.of(ex.getMessage())); }
        var previous=latest(org,row);
        if(!unique.add(row.kind()+":"+row.serviceId()+":"+row.branchId())) errors.add("Duplicate record and pricing scope");
        if(!Objects.equals(previous.get("id"),row.baseVersionId())) errors.add("Price changed; reload and preview again");
        if("INITIAL".equals(mode) && !previous.isEmpty()) errors.add("Initial price already published in this scope");
        if("REVISION".equals(mode) && previous.isEmpty()) errors.add("Publish an initial price in this scope first");
        if(!money(row.price())) errors.add("Explicit nonnegative price with at most four decimals is required");
        if(row.effectiveFrom()==null) errors.add("Effective date with timezone is required");
        else {
            if(!previous.isEmpty() && !row.effectiveFrom().isAfter(((Timestamp)previous.get("effective_from")).toInstant()))
                errors.add("Effective date must follow the latest published version");
            // Allow normal preview/confirmation latency, never backdate historical financial periods.
            if(row.effectiveFrom().isBefore(Instant.now().minusSeconds(1800))) errors.add("Effective date cannot be backdated more than 30 minutes");
        }
        if(row.reason()==null || row.reason().isBlank() || row.reason().length()>500) errors.add("Reason is required (maximum 500 characters)");
        if(!Objects.equals(row.definitionVersionId(),item.get("definition_version_id"))) errors.add("Package definition changed; reload catalog");
        if(!Set.of("ACTIVE","AVAILABLE","OCCUPIED","CLEANING","MAINTENANCE").contains(String.valueOf(item.get("inventory_status"))))
            errors.add("Inventory is not active for pricing");
        return new Result(row,(BigDecimal)previous.get("price"),errors);
    }
    @Transactional
    public Preview preview(Batch batch) {
        UUID org=owner();
        if(batch==null || !Set.of("INITIAL","REVISION").contains(batch.mode()==null?"":batch.mode()) || batch.rows()==null
            || batch.rows().isEmpty() || batch.rows().size()>500) throw invalid("Provide INITIAL or REVISION and 1 to 500 rows");
        Set<String> unique=new HashSet<>();
        var results=batch.rows().stream().map(r->validate(org,r,batch.mode(),unique)).toList();
        if(results.stream().anyMatch(r->!r.errors().isEmpty())) return new Preview(null,false,results);
        UUID op=UUID.randomUUID();
        jdbc.update("insert into ipd_price_operations(id,organization_id,actor_id,mode) values(?,?,?,?)",op,org,auth.currentUserId(),batch.mode());
        for(int i=0;i<batch.rows().size();i++) {
            var r=batch.rows().get(i);
            jdbc.update("""
                insert into ipd_price_operation_rows(operation_id,row_number,kind,service_id,branch_id,price,effective_from,reason,base_version_id,definition_version_id)
                values(?,?,?,?,?,?,?,?,?,?)
                """,op,i,r.kind(),r.serviceId(),r.branchId(),r.price(),Timestamp.from(r.effectiveFrom()),r.reason(),r.baseVersionId(),r.definitionVersionId());
        }
        return new Preview(op,true,results);
    }
    public static BigDecimal adjust(BigDecimal old,String action,BigDecimal value) {
        if(!money(value)) throw new BusinessValidationException("IPD_ADJUSTMENT_INVALID","Nonnegative adjustment with at most four decimals is required");
        BigDecimal result=switch(action==null?"":action) {
            case "SET" -> value;
            case "INCREASE_FIXED" -> old.add(value);
            case "DECREASE_FIXED" -> old.subtract(value);
            case "INCREASE_PERCENT" -> old.multiply(BigDecimal.ONE.add(value.movePointLeft(2)));
            case "DECREASE_PERCENT" -> old.multiply(BigDecimal.ONE.subtract(value.movePointLeft(2)));
            default -> throw new BusinessValidationException("IPD_ADJUSTMENT_INVALID","Unsupported adjustment action");
        };
        result=result.setScale(4,RoundingMode.HALF_UP);
        if(!money(result)) throw new BusinessValidationException("IPD_ADJUSTMENT_INVALID","Proposed price is negative or exceeds money precision");
        return result;
    }
    @Transactional
    public Preview adjustments(List<Adjustment> adjustments) {
        UUID org=owner();
        if(adjustments==null || adjustments.isEmpty() || adjustments.size()>500) throw invalid("Provide 1 to 500 adjustments");
        List<Row> rows=new ArrayList<>();
        for(var a:adjustments) {
            if(a==null) throw invalid("Adjustment is required");
            inventory(org,a.kind(),a.serviceId(),a.branchId());
            Row seed=new Row(a.kind(),a.serviceId(),a.branchId(),null,a.effectiveFrom(),a.reason(),a.baseVersionId(),a.definitionVersionId());
            var prior=latest(org,seed);
            if(prior.isEmpty()) throw invalid("Revision requires an existing price in the selected scope");
            rows.add(new Row(a.kind(),a.serviceId(),a.branchId(),adjust((BigDecimal)prior.get("price"),a.action(),a.value()),
                a.effectiveFrom(),a.reason(),a.baseVersionId(),a.definitionVersionId()));
        }
        return preview(new Batch("REVISION",rows));
    }
    @Transactional
    public Map<String,Object> publish(UUID op) {
        UUID org=owner();
        var operations=jdbc.queryForList("select * from ipd_price_operations where id=? and organization_id=? and actor_id=? for update",op,org,auth.currentUserId());
        if(operations.isEmpty()) throw new AuthorizationException("IPD_PREVIEW_NOT_FOUND","Preview is unavailable");
        var operation=operations.getFirst();
        if(operation.get("published_at")!=null) return Map.of("operationId",op,"published",true);
        if(((Timestamp)operation.get("created_at")).toInstant().isBefore(Instant.now().minusSeconds(1800))) throw invalid("Preview expired; preview again");
        var rows=jdbc.query("select * from ipd_price_operation_rows where operation_id=? order by kind,service_id,branch_id nulls first",(rs,n)->new Row(
            rs.getString("kind"),rs.getObject("service_id",UUID.class),rs.getObject("branch_id",UUID.class),rs.getBigDecimal("price"),
            rs.getTimestamp("effective_from").toInstant(),rs.getString("reason"),rs.getObject("base_version_id",UUID.class),rs.getObject("definition_version_id",UUID.class)),op);
        // Hospital lock also serializes central/branch publications and avoids lock ordering deadlocks.
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"ipd-pricing:"+org);
        Set<String> unique=new HashSet<>();
        for(var row:rows) {
            var checked=validate(org,row,(String)operation.get("mode"),unique);
            if(!checked.errors().isEmpty()) throw new BusinessValidationException("IPD_PREVIEW_STALE",String.join("; ",checked.errors()));
        }
        String currency=jdbc.queryForObject("select currency_code from organizations where id=?",String.class,org);
        if(currency==null || !currency.trim().matches("[A-Z]{3}")) throw invalid("Hospital currency must be configured");
        for(var r:rows) {
            Long number=jdbc.queryForObject("""
                select coalesce(max(version_number),0)+1 from service_price_versions where organization_id=? and service_kind=?
                and service_id=? and branch_id is not distinct from ?::uuid and ipd_pricing
                """,Long.class,org,r.kind(),r.serviceId(),r.branchId());
            jdbc.update("""
                insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,previous_price,currency_code,
                effective_from,status,change_reason,created_by,created_at,updated_at,version_number,operation_id,ipd_pricing,ipd_definition_version_id)
                values(?,?,?,?,?,?,?,?,?,'PUBLISHED',?,?,now(),now(),?,?,true,?)
                """,UUID.randomUUID(),org,r.branchId(),r.kind(),r.serviceId(),r.price(),latest(org,r).get("price"),currency.trim(),
                Timestamp.from(r.effectiveFrom()),r.reason(),auth.currentUserId(),number,op,r.definitionVersionId());
        }
        jdbc.update("update ipd_price_operations set published_at=now() where id=?",op);
        identities.prepare(org,null);
        audit.record(AuditService.AuditEntry.of("IPD","PUBLISH_PRICING","IpdPriceOperation",op).withOrganization(org));
        return Map.of("operationId",op,"published",true);
    }
    @Transactional(readOnly=true)
    public Effective resolve(UUID org,String kind,UUID service,UUID branch,Instant at) {
        auth.requireOrganizationMatch(org);
        if(!auth.hasRole("HOSPITAL_OWNER") && !Objects.equals(branch,auth.requireBranchId()))
            throw new AuthorizationException("IPD_BRANCH_ACCESS_DENIED","Effective price requires your branch");
        inventory(org,kind,service,branch);
        return jdbc.query("""
            select id,price,currency_code,branch_id,effective_from,service_kind,service_id,ipd_definition_version_id
            from service_price_versions where organization_id=? and service_kind=? and service_id=? and ipd_pricing
            and effective_from<=? and (branch_id=? or branch_id is null)
            order by case when branch_id is null then 1 else 0 end,effective_from desc limit 1
            """,(rs,n)->new Effective(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getString(3).trim(),rs.getObject(4,UUID.class),
                rs.getTimestamp(5).toInstant(),rs.getString(6),rs.getObject(7,UUID.class),rs.getObject(8,UUID.class)),org,kind,service,Timestamp.from(at),branch)
                .stream().findFirst().orElse(null);
    }
    @Transactional(readOnly=true)
    public Effective accommodation(UUID org,UUID branch,UUID bed,Instant at) {
        var inventory=inventory(org,"IPD_BED",bed,branch);
        Effective price=resolve(org,"IPD_BED",bed,branch,at);
        if(price==null && inventory.get("room_id")!=null) price=resolve(org,"IPD_ROOM",(UUID)inventory.get("room_id"),branch,at);
        if(price==null && inventory.get("ward_id")!=null) price=resolve(org,"IPD_WARD",(UUID)inventory.get("ward_id"),branch,at);
        return price;
    }
    @Transactional(readOnly=true)
    public Map<String,Object> catalog(String kind,UUID branch,String search,String status,int page,int size) {
        UUID org=owner(); branch(org,branch);
        if(!KINDS.contains(kind==null?"":kind)) throw invalid("Unsupported IPD price kind");
        int limit=Math.clamp(size,1,100), offset=Math.max(0,page)*limit;
        String term="%"+(search==null?"":search.toLowerCase(Locale.ROOT))+"%";
        String query="""
            from ipd_pricing_inventory i
            left join branches b on b.id=i.branch_id
            left join wards w on w.id=i.ward_id
            left join rooms r on r.id=i.room_id
            left join lateral (select p.* from service_price_versions p where p.organization_id=i.organization_id
              and p.service_kind=i.kind and p.service_id=i.service_id and p.ipd_pricing and p.effective_from<=now()
              and (p.branch_id=? or p.branch_id is null)
              order by case when p.branch_id is null then 1 else 0 end,p.effective_from desc limit 1) v on true
            left join lateral (select p.* from service_price_versions p where p.organization_id=i.organization_id
              and p.service_kind=i.kind and p.service_id=i.service_id and p.ipd_pricing and p.effective_from>now()
              and p.branch_id is not distinct from ?::uuid order by p.effective_from limit 1) n on true
            left join lateral (select p.id from service_price_versions p where p.organization_id=i.organization_id
              and p.service_kind=i.kind and p.service_id=i.service_id and p.ipd_pricing
              and p.branch_id is not distinct from ?::uuid order by p.version_number desc limit 1) h on true
            where i.organization_id=? and i.kind=? and (?::uuid is null or i.branch_id=? or i.branch_id is null)
              and (lower(i.name) like ? or lower(i.code) like ?)
              and (?::text is null or (case when v.id is null then 'PRICING_REQUIRED' else 'CONFIGURED' end)=?)
            """;
        Object[] params={branch,branch,branch,org,kind,branch,branch,term,term,status,status};
        var args=new ArrayList<>(Arrays.asList(params)); args.add(limit);args.add(offset);
        var items=jdbc.queryForList("""
            select i.*,b.name as branch_name,w.name as ward_name,r.room_number,
            v.id as current_version_id,v.price as current_price,v.currency_code,v.effective_from,v.created_by as published_by,
            v.version_number,v.branch_id as effective_scope_branch_id,n.price as scheduled_price,n.effective_from as scheduled_from,
            h.id as base_version_id,
            case when v.id is null then 'PRICING_REQUIRED' else 'CONFIGURED' end as pricing_status
            """+query+" order by i.name,i.service_id limit ? offset ?",args.toArray());
        if("IPD_BED".equals(kind)) for(var item:items) {
            var applicable=accommodation(org,(UUID)item.get("branch_id"),(UUID)item.get("service_id"),Instant.now());
            item.put("applicable_price",applicable==null?null:applicable.amount());
            item.put("applicable_price_kind",applicable==null?null:applicable.kind());
            item.put("applicable_price_version_id",applicable==null?null:applicable.versionId());
        }
        Long total=jdbc.queryForObject("select count(*) "+query,Long.class,params);
        return Map.of("items",items,"totalElements",total,"page",Math.max(0,page),"size",limit);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> history(String kind,UUID service,UUID branch,boolean upcoming,int page,int size) {
        UUID org=owner(); branch(org,branch);
        if(service!=null) inventory(org,kind,service,branch);
        int limit=Math.clamp(size,1,100);
        String where="""
            where organization_id=? and ipd_pricing and (?::text is null or service_kind=?)
            and (?::uuid is null or service_id=?) and (?::uuid is null or branch_id=? or branch_id is null)
            and (not ? or effective_from>now())
            """;
        var args=new ArrayList<Object>(Arrays.asList(org,kind,kind,service,service,branch,branch,upcoming));
        Long count=jdbc.queryForObject("select count(*) from service_price_versions "+where,Long.class,args.toArray());
        args.add(limit);args.add(Math.max(0,page)*limit);
        return Map.of("items",jdbc.queryForList("select *,case when effective_from>now() then 'SCHEDULED' else 'PUBLISHED' end as temporal_status from service_price_versions "+where+" order by effective_from desc,id limit ? offset ?",args.toArray()),"totalElements",count);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> branches() {
        return jdbc.queryForList("select id,name from branches where organization_id=? order by name",owner());
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> billingServices(UUID branch) {
        UUID org=owner();branch(org,branch);
        return jdbc.queryForList("select id,branch_id,name,code,'BILLING_SERVICE' as service_kind from service_masters where organization_id=? and (?::uuid is null or branch_id=? or branch_id is null) union all select id,null,name,code,'RADIOLOGY_PROCEDURE' from radiology_procedures where organization_id=? order by name,code",org,branch,branch,org);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> paymentMethods() {
        return Map.of("items",jdbc.queryForList("select id,name,code from payment_methods where organization_id=? and status='ACTIVE' order by name,id",owner()));
    }
}
