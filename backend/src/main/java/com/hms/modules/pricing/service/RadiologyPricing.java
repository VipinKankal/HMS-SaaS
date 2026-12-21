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

/** Financial versions are append-only. Reads resolve time directly without activation writes. */
@Service
public class RadiologyPricing {
    public record Row(UUID procedureId, UUID branchId, BigDecimal amount, Instant effectiveFrom,
                      String reason, UUID baseVersionId, BigDecimal overridePrice) {
        public Row(UUID procedureId,UUID branchId,BigDecimal amount,Instant effectiveFrom,String reason,UUID baseVersionId) {
            this(procedureId,branchId,amount,effectiveFrom,reason,baseVersionId,null);
        }
    }
    public record Batch(String mode, String adjustment, List<Row> rows) {}
    public record Result(Row change, BigDecimal oldPrice, BigDecimal proposedPrice, BigDecimal difference,
                         String currency, List<String> errors) {}
    public record Preview(UUID operationId, boolean valid, List<Result> rows) {}
    public record Effective(UUID versionId, BigDecimal price, String currency, UUID branchId, Instant effectiveFrom) {}
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final AuditService audit;
    public RadiologyPricing(JdbcTemplate jdbc, AuthorizationService auth, AuditService audit) {
        this.jdbc=jdbc; this.auth=auth; this.audit=audit;
    }
    private UUID owner() { auth.requireRole("HOSPITAL_OWNER"); return auth.requireOrganizationId(); }
    public void branch(UUID org, UUID branch) {
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from branches where id=? and organization_id=? and status='ACTIVE'",Integer.class,branch,org)))
            throw new AuthorizationException("RADIOLOGY_BRANCH_DENIED","Branch unavailable in your hospital");
    }
    private void scope(UUID org, UUID procedure, UUID branch) {
        branch(org,branch);
        if(procedure==null || !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from radiology_procedures where id=? and organization_id=? and status='ACTIVE' and deleted_at is null and (branch_id is null or branch_id is not distinct from ?::uuid)",Integer.class,procedure,org,branch)))
            throw new AuthorizationException("RADIOLOGY_SERVICE_DENIED","Active imaging service unavailable in your hospital");
    }
    private String currency(UUID org) {
        String currency=jdbc.queryForObject("select currency_code from organizations where id=?",String.class,org);
        if(currency==null || !currency.matches("[A-Z]{3}"))
            throw new BusinessValidationException("RADIOLOGY_CURRENCY_REQUIRED","Configure the hospital currency before publication");
        return currency;
    }
    private static final String VALID_VERSION="service_kind='RADIOLOGY_PROCEDURE' and status in ('PUBLISHED','ACTIVE','SCHEDULED','SUPERSEDED')";
    @Transactional(readOnly=true)
    public Effective resolve(UUID org, UUID procedure, UUID branch, Instant at) {
        auth.requireOrganizationMatch(org); scope(org,procedure,branch);
        return jdbc.query("select id,price,currency_code,branch_id,effective_from from service_price_versions where "
            +VALID_VERSION+" and organization_id=? and service_id=? and effective_from<=? and (branch_id=? or branch_id is null) "
            +"order by case when branch_id is null then 1 else 0 end,effective_from desc,created_at desc,id desc limit 1",
            (rs,n)->new Effective(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getString(3),rs.getObject(4,UUID.class),rs.getTimestamp(5).toInstant()),
            org,procedure,Timestamp.from(at),branch).stream().findFirst().orElse(null);
    }
    private Effective latest(UUID org, UUID procedure, UUID branch) {
        return jdbc.query("select id,price,currency_code,branch_id,effective_from from service_price_versions where "+VALID_VERSION
            +" and organization_id=? and service_id=? and branch_id is not distinct from ?::uuid order by effective_from desc,created_at desc,id desc limit 1",
            (rs,n)->new Effective(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getString(3),rs.getObject(4,UUID.class),rs.getTimestamp(5).toInstant()),
            org,procedure,branch).stream().findFirst().orElse(null);
    }
    static BigDecimal calculate(BigDecimal base, BigDecimal value, String adjustment) {
        if(value==null || value.signum()<0 || value.stripTrailingZeros().scale()>4 || value.precision()-value.scale()>15)
            throw new IllegalArgumentException("Amount must be nonnegative, with at most four decimals and fifteen integer digits");
        BigDecimal price;
        if("EXACT".equals(adjustment)) price=value;
        else {
            if(base==null) throw new IllegalArgumentException("A published base price is required for adjustments");
            if("PERCENT_DECREASE".equals(adjustment) && value.compareTo(new BigDecimal("100"))>0)
                throw new IllegalArgumentException("Percentage decrease cannot exceed 100");
            price=switch(adjustment) {
                case "INCREASE" -> base.add(value);
                case "DECREASE" -> base.subtract(value);
                case "PERCENT_INCREASE" -> base.multiply(BigDecimal.ONE.add(value.movePointLeft(2)));
                case "PERCENT_DECREASE" -> base.multiply(BigDecimal.ONE.subtract(value.movePointLeft(2)));
                default -> throw new IllegalArgumentException("Unknown adjustment");
            };
        }
        price=price.setScale(4,RoundingMode.HALF_UP);
        if(price.signum()<0 || price.precision()-price.scale()>15) throw new IllegalArgumentException("Result is outside the monetary range");
        return price;
    }
    @Transactional
    public Preview preview(Batch batch) {
        UUID org=owner();
        if(batch==null || !Set.of("INITIAL","REVISION").contains(batch.mode()==null?"":batch.mode())
            || batch.rows()==null || batch.rows().isEmpty() || batch.rows().size()>500)
            throw new BusinessValidationException("RADIOLOGY_BATCH_INVALID","Specify INITIAL or REVISION and 1 to 500 rows");
        String currency=currency(org), adjustment=batch.adjustment()==null?"EXACT":batch.adjustment();
        Set<String> seen=new HashSet<>(); List<Result> results=new ArrayList<>();
        for(Row row:batch.rows()) {
            List<String> errors=new ArrayList<>(); BigDecimal old=null,proposed=null;
            if(row==null) {results.add(new Result(null,null,null,null,currency,List.of("Row is required")));continue;}
            try {
                scope(org,row.procedureId(),row.branchId());
                Effective latest=latest(org,row.procedureId(),row.branchId());
                old=latest==null?null:latest.price();
                if(!seen.add(row.procedureId()+":"+row.branchId())) errors.add("Duplicate service and scope");
                if(!Objects.equals(latest==null?null:latest.versionId(),row.baseVersionId())) errors.add("Stale base version; reload the scope");
                if("INITIAL".equals(batch.mode()) && latest!=null) errors.add("Scope already has published pricing");
                if("REVISION".equals(batch.mode()) && latest==null) errors.add("Publish an initial price for this scope first");
                if(row.effectiveFrom()==null) errors.add("Effective timestamp with timezone is required");
                else if(latest!=null && !row.effectiveFrom().isAfter(latest.effectiveFrom())) errors.add("Effective date must follow the latest scope version");
                if(row.reason()==null || row.reason().isBlank() || row.reason().length()>500) errors.add("Reason is required (maximum 500 characters)");
                if(latest!=null && !currency.equals(latest.currency())) errors.add("Currency changes require a separate approved conversion policy");
                proposed=row.overridePrice()==null?calculate(old,row.amount(),adjustment):calculate(old,row.overridePrice(),"EXACT");
            } catch(AuthorizationException | IllegalArgumentException ex) { errors.add(ex.getMessage()); }
            results.add(new Result(row,old,proposed,old==null || proposed==null?null:proposed.subtract(old),currency,List.copyOf(errors)));
        }
        if(results.stream().anyMatch(r->!r.errors().isEmpty())) return new Preview(null,false,results);
        UUID id=UUID.randomUUID();
        jdbc.update("insert into radiology_price_operations(id,organization_id,actor_id,currency_code) values(?,?,?,?)",id,org,auth.currentUserId(),currency);
        for(int i=0;i<results.size();i++) {
            Result result=results.get(i); Row r=result.change();
            jdbc.update("""
                insert into radiology_price_operation_rows(operation_id,row_number,procedure_id,branch_id,price,previous_price,effective_from,reason,base_version_id)
                values(?,?,?,?,?,?,?,?,?)
                """,id,i,r.procedureId(),r.branchId(),result.proposedPrice(),result.oldPrice(),Timestamp.from(r.effectiveFrom()),r.reason(),r.baseVersionId());
        }
        return new Preview(id,true,results);
    }
    @Transactional
    public Map<String,Object> publish(UUID id) {
        UUID org=owner();
        var ops=jdbc.queryForList("select * from radiology_price_operations where id=? and organization_id=? and actor_id=? for update",id,org,auth.currentUserId());
        if(ops.isEmpty()) throw new AuthorizationException("RADIOLOGY_PREVIEW_DENIED","Preview unavailable");
        var op=ops.getFirst();
        if(op.get("published_at")!=null) return Map.of("operationId",id,"published",true);
        if(((Timestamp)op.get("created_at")).toInstant().isBefore(Instant.now().minusSeconds(1800)))
            throw new BusinessValidationException("RADIOLOGY_PREVIEW_EXPIRED","Preview expired; validate again");
        if(!Objects.equals(currency(org),op.get("currency_code")))
            throw new BusinessValidationException("RADIOLOGY_CURRENCY_CHANGED","Hospital currency changed; preview again");
        var rows=jdbc.queryForList("select * from radiology_price_operation_rows where operation_id=? order by procedure_id,row_number",id);
        rows.stream().map(r->(UUID)r.get("procedure_id")).distinct().sorted().forEach(procedure->jdbc.queryForObject(
            "select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"radiology-price:"+org+":"+procedure));
        for(var r:rows) {
            UUID procedure=(UUID)r.get("procedure_id"), branch=(UUID)r.get("branch_id"); scope(org,procedure,branch);
            Effective base=latest(org,procedure,branch);
            if(!Objects.equals(base==null?null:base.versionId(),r.get("base_version_id")))
                throw new BusinessValidationException("RADIOLOGY_PREVIEW_STALE","Price changed; reload and preview again");
        }
        for(var r:rows) {
            UUID procedure=(UUID)r.get("procedure_id"), branch=(UUID)r.get("branch_id");
            Long next=jdbc.queryForObject("select coalesce(max(version_number),0)+1 from service_price_versions where organization_id=? and service_kind='RADIOLOGY_PROCEDURE' and service_id=? and branch_id is not distinct from ?::uuid",Long.class,org,procedure,branch);
            jdbc.update("""
                insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,previous_price,
                currency_code,effective_from,status,change_reason,created_by,created_at,updated_at,version_number,operation_id,radiology_pricing)
                values(?,?,?,'RADIOLOGY_PROCEDURE',?,?,?,?,?,'PUBLISHED',?,?,now(),now(),?,?,true)
                """,UUID.randomUUID(),org,branch,procedure,r.get("price"),r.get("previous_price"),op.get("currency_code"),r.get("effective_from"),
                r.get("reason"),auth.currentUserId(),next,id);
        }
        jdbc.update("update radiology_price_operations set published_at=now() where id=?",id);
        audit.record(AuditService.AuditEntry.of("RADIOLOGY_PRICING","PUBLISH","RadiologyPriceOperation",id).withOrganization(org));
        return Map.of("operationId",id,"published",true);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> catalog(UUID branch, String search) {
        UUID org=auth.requireOrganizationId();
        if (!auth.hasRole("HOSPITAL_OWNER")) {
            auth.requireAnyRole("HOSPITAL_ADMIN", "RECEPTIONIST");
            UUID sessionBranch = auth.requireBranchId();
            if (branch != null && !branch.equals(sessionBranch))
                throw new AuthorizationException("RADIOLOGY_BRANCH_DENIED", "Branch unavailable");
            branch = sessionBranch;
        }
        branch(org,branch);
        String term="%"+(search==null?"":search.trim().toLowerCase(Locale.ROOT))+"%";
        return jdbc.queryForList("""
            select t.id,t.code,t.name,t.status,t.body_part,t.category_id,c.name as category,t.modality_id,m.name as modality,
            v.id as latest_version_id,v.price as latest_price,v.effective_from as latest_effective_from,
            a.id as current_version_id,a.price as current_price,a.currency_code,a.branch_id as applied_branch_id,
            a.effective_from,a.created_by,a.created_at,
            s.price as scheduled_price,s.effective_from as scheduled_from,
            case when a.id is null and s.id is not null then 'SCHEDULED'
                 when a.id is null then 'PRICING_PENDING' else 'ACTIVE' end as pricing_status
            from radiology_procedures t left join radiology_procedure_categories c on c.id=t.category_id
            left join radiology_modalities m on m.id=t.modality_id and m.organization_id=t.organization_id
            left join lateral (select * from service_price_versions p where p.organization_id=t.organization_id
              and p.service_id=t.id and p.service_kind='RADIOLOGY_PROCEDURE' and p.status<>'CANCELLED'
              and p.branch_id is not distinct from ?::uuid order by p.effective_from desc,p.created_at desc,p.id desc limit 1) v on true
            left join lateral (select * from service_price_versions p where p.organization_id=t.organization_id
              and p.service_id=t.id and p.service_kind='RADIOLOGY_PROCEDURE' and p.status<>'CANCELLED'
              and (p.branch_id=? or p.branch_id is null) and p.effective_from<=now()
              order by case when p.branch_id is null then 1 else 0 end,p.effective_from desc,p.created_at desc,p.id desc limit 1) a on true
            left join lateral (select * from service_price_versions p where p.organization_id=t.organization_id
              and p.service_id=t.id and p.service_kind='RADIOLOGY_PROCEDURE' and p.status<>'CANCELLED'
              and (p.branch_id=? or p.branch_id is null) and p.effective_from>now()
              and (p.branch_id is not null or not exists(select 1 from service_price_versions x where x.organization_id=p.organization_id
                and x.service_kind=p.service_kind and x.service_id=p.service_id and x.branch_id=?
                and x.status<>'CANCELLED' and x.effective_from<=p.effective_from))
              order by p.effective_from,case when p.branch_id is null then 1 else 0 end limit 1) s on true
            where t.organization_id=? and t.status='ACTIVE' and t.deleted_at is null and (t.branch_id is null or t.branch_id is not distinct from ?::uuid)
            and (lower(t.name) like ? or lower(t.code) like ?) order by t.name,t.id
            """,branch,branch,branch,branch,org,branch,term,term);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> history(UUID procedure, UUID branch) {
        UUID org=owner(); branch(org,branch);
        if(procedure!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from radiology_procedures where id=? and organization_id=? and (branch_id is null or branch_id is not distinct from ?::uuid)",Integer.class,procedure,org,branch)))
            throw new AuthorizationException("RADIOLOGY_SERVICE_DENIED","Imaging service unavailable");
        return jdbc.queryForList("""
            select p.*,t.name,t.code,case when p.status='CANCELLED' then 'CANCELLED'
              when p.effective_from>now() then 'SCHEDULED'
              when exists(select 1 from service_price_versions n where n.organization_id=p.organization_id
                and n.service_kind=p.service_kind and n.service_id=p.service_id and n.branch_id is not distinct from p.branch_id
                and n.status<>'CANCELLED' and n.effective_from<=now() and n.effective_from>p.effective_from)
              then 'SUPERSEDED' else 'ACTIVE' end as temporal_status
            from service_price_versions p join radiology_procedures t on t.id=p.service_id and t.organization_id=p.organization_id
            where p.organization_id=? and p.service_kind='RADIOLOGY_PROCEDURE'
              and (?::uuid is null or p.service_id=?) and p.branch_id is not distinct from ?::uuid
            order by p.effective_from desc,p.created_at desc,p.id desc
            """,org,procedure,procedure,branch);
    }
}
