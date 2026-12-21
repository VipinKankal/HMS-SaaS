package com.hms.modules.pricing.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.audit.service.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Persisted preview and all-or-nothing, append-only publication. Status is derived from time. */
@Service
public class LaboratoryPricing {
    public record Row(UUID testId, UUID branchId, BigDecimal price, BigDecimal mrp,
                      BigDecimal sellingPrice, Instant effectiveFrom, String reason, UUID baseVersionId) {}
    public record Result(Row change, List<String> errors, BigDecimal oldPrice, BigDecimal newPrice, BigDecimal difference) {}
    public record Adjustment(UUID testId, UUID branchId, String method, BigDecimal amount,
                             Instant effectiveFrom, String reason, UUID baseVersionId) {}
    public record Preview(UUID operationId, boolean valid, List<Result> rows) {}
    public record Effective(UUID versionId, BigDecimal rate, UUID branchId, Instant effectiveFrom) {}
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final AuditService audit;
    public LaboratoryPricing(JdbcTemplate jdbc, AuthorizationService auth, AuditService audit) {
        this.jdbc=jdbc; this.auth=auth; this.audit=audit;
    }
    private UUID owner() { auth.requireRole("HOSPITAL_OWNER"); return auth.requireOrganizationId(); }
    private void scope(UUID org, UUID test, UUID branch) {
        if (!Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from lab_test_masters where id=? and organization_id=? and status='ACTIVE' and deleted_at is null and (branch_id is null or branch_id is not distinct from ?::uuid)",Integer.class,test,org,branch)))
            throw new AuthorizationException("LAB_TEST_ACCESS_DENIED","Laboratory test is not in the active catalog for your hospital");
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED","Branch is unavailable in your hospital");
    }
    @Transactional(readOnly=true)
    public Effective resolve(UUID org, UUID test, UUID branch, Instant at) {
        auth.requireOrganizationMatch(org);
        scope(org,test,branch);
        List<Effective> branchPrices=jdbc.query("""
            select id,coalesce(selling_price,price),branch_id,effective_from
            from service_price_versions where organization_id=? and service_kind='LAB_TEST'
            and service_id=? and effective_from<=?
            and (branch_id=? or branch_id is null)
            order by case when branch_id is null then 1 else 0 end,effective_from desc,created_at desc limit 1
            """,(rs,n)->new Effective(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getObject(3,UUID.class),
                rs.getTimestamp(4).toInstant()),org,test,Timestamp.from(at),branch);
        if(!branchPrices.isEmpty()) return branchPrices.getFirst();
        return jdbc.query("""
            select id,coalesce(selling_price,price),branch_id,effective_from from service_price_versions
            where organization_id=? and service_kind='LAB_TEST' and service_id=? and branch_id is null
            and effective_from<=? order by effective_from desc,created_at desc limit 1
            """,(rs,n)->new Effective(rs.getObject(1,UUID.class),rs.getBigDecimal(2),null,rs.getTimestamp(4).toInstant()),
            org,test,Timestamp.from(at)).stream().findFirst().orElse(null);
    }
    private UUID latest(UUID org, UUID test, UUID branch) {
        return jdbc.query("""
            select id from service_price_versions where organization_id=? and service_kind='LAB_TEST'
            and service_id=? and branch_id is not distinct from ?::uuid and lab_pricing
            order by effective_from desc,created_at desc limit 1
            """,(rs,n)->rs.getObject(1,UUID.class),org,test,branch).stream().findFirst().orElse(null);
    }
    static boolean money(BigDecimal value) {
        return value!=null && value.signum()>=0 && value.stripTrailingZeros().scale()<=4
            && value.precision()-value.scale()<=15;
    }
    static BigDecimal calculate(String method, BigDecimal amount, BigDecimal current) {
        if (!money(amount)) throw new BusinessValidationException("LAB_AMOUNT_INVALID", "Adjustment must be a valid nonnegative amount");
        if (method == null) throw new BusinessValidationException("LAB_METHOD_INVALID", "Adjustment method is required");
        if (!"EXACT".equals(method) && current == null)
            throw new BusinessValidationException("LAB_BASE_PRICE_REQUIRED", "Initial pricing requires an exact amount");
        BigDecimal result = switch(method) {
            case "EXACT" -> amount;
            case "FIXED_INCREASE" -> current.add(amount);
            case "FIXED_DECREASE" -> current.subtract(amount);
            case "PERCENT_INCREASE" -> current.add(current.multiply(amount).movePointLeft(2));
            case "PERCENT_DECREASE" -> current.subtract(current.multiply(amount).movePointLeft(2));
            default -> throw new BusinessValidationException("LAB_METHOD_INVALID", "Unknown adjustment method");
        };
        if ("PERCENT_DECREASE".equals(method) && amount.compareTo(new BigDecimal("100")) > 0)
            throw new BusinessValidationException("LAB_AMOUNT_INVALID", "Percentage decrease cannot exceed 100");
        result=result.setScale(4, RoundingMode.HALF_UP);
        if (!money(result)) throw new BusinessValidationException("LAB_AMOUNT_INVALID", "Result is negative or exceeds supported precision");
        return result;
    }
    @Transactional
    public Preview previewAdjustments(List<Adjustment> adjustments) {
        UUID org=owner();
        if(adjustments==null || adjustments.isEmpty() || adjustments.size()>500)
            throw new BusinessValidationException("LAB_BATCH_INVALID", "Provide 1 to 500 price rows");
        lockTests(org,adjustments.stream().filter(Objects::nonNull).map(a -> a.testId()).filter(Objects::nonNull).toList());
        List<Row> rows=new ArrayList<>();
        List<Result> errors=new ArrayList<>();
        for (Adjustment a:adjustments) {
            if (a==null) {
                errors.add(new Result(null,List.of("Row is required"),null,null,null));
                continue;
            }
            scope(org,a.testId(),a.branchId());
            Effective current=resolve(org,a.testId(),a.branchId(),Instant.now());
            try {
                BigDecimal price=calculate(a.method(),a.amount(),current==null?null:current.rate());
                rows.add(new Row(a.testId(),a.branchId(),price,null,null,a.effectiveFrom(),a.reason(),a.baseVersionId()));
                errors.add(new Result(rows.getLast(),List.of(),current==null?null:current.rate(),price,
                    current==null?null:price.subtract(current.rate())));
            } catch(BusinessValidationException ex) {
                errors.add(new Result(new Row(a.testId(),a.branchId(),null,null,null,a.effectiveFrom(),a.reason(),a.baseVersionId()),
                    List.of(ex.getMessage()),current==null?null:current.rate(),null,null));
            }
        }
        if(errors.stream().anyMatch(r->!r.errors().isEmpty())) return new Preview(null,false,errors);
        return preview(rows);
    }
    private List<String> validate(UUID org, Row row, Set<String> scopes) {
        List<String> errors=new ArrayList<>();
        if(row==null) return List.of("Row is required");
        scope(org,row.testId(),row.branchId());
        if (!"ACTIVE".equals(jdbc.queryForObject("select status from lab_test_masters where id=? for share",String.class,row.testId())))
            errors.add("Only active catalog tests can receive a new price");
        if(!scopes.add(row.testId()+":"+row.branchId())) errors.add("Duplicate test and pricing scope");
        UUID latest=latest(org,row.testId(),row.branchId());
        if(!Objects.equals(latest,row.baseVersionId())) errors.add("Price changed; reload and preview again");
        if(row.effectiveFrom()==null) errors.add("Effective date with timezone is required");
        else if(latest!=null) {
            Instant previous=jdbc.queryForObject("select effective_from from service_price_versions where id=?",Timestamp.class,latest).toInstant();
            if(!row.effectiveFrom().isAfter(previous)) errors.add("Effective date must follow the latest published version");
        }
        if(!money(row.price())) errors.add("Price must be nonnegative with at most four decimal places");
        if(row.mrp()!=null && !money(row.mrp())) errors.add("Invalid MRP");
        if(row.sellingPrice()!=null && !money(row.sellingPrice())) errors.add("Invalid selling price");
        // No universal MRP ceiling is asserted here; applicable legal policy must be verified separately.
        if(row.reason()==null || row.reason().isBlank() || row.reason().length()>500) errors.add("Reason is required (maximum 500 characters)");
        return errors;
    }
    @Transactional
    public Preview preview(List<Row> rows) {
        UUID org=owner();
        if(rows==null || rows.isEmpty() || rows.size()>500)
            throw new BusinessValidationException("LAB_BATCH_INVALID","Provide 1 to 500 price rows");
        lockTests(org,rows.stream().filter(Objects::nonNull).map(row -> row.testId()).filter(Objects::nonNull).toList());
        Set<String> scopes=new HashSet<>();
        List<Result> results=rows.stream().map(row->{
            List<String> errors=validate(org,row,scopes);
            Effective current=row==null?null:resolve(org,row.testId(),row.branchId(),Instant.now());
            BigDecimal price=row==null?null:(row.sellingPrice()==null?row.price():row.sellingPrice());
            return new Result(row,errors,current==null?null:current.rate(),price,
                current==null || price==null?null:price.subtract(current.rate()));
        }).toList();
        if(results.stream().anyMatch(r->!r.errors().isEmpty())) return new Preview(null,false,results);
        UUID id=UUID.randomUUID();
        jdbc.update("insert into laboratory_price_operations(id,organization_id,actor_id) values(?,?,?)",id,org,auth.currentUserId());
        for(int i=0;i<rows.size();i++) {
            Row r=rows.get(i);
            jdbc.update("""
                insert into laboratory_price_operation_rows(operation_id,row_number,test_id,branch_id,price,mrp,
                selling_price,effective_from,reason,base_version_id,effective_base_version_id) values(?,?,?,?,?,?,?,?,?,?,?)
                """,id,i,r.testId(),r.branchId(),r.price(),r.mrp(),r.sellingPrice(),Timestamp.from(r.effectiveFrom()),r.reason(),r.baseVersionId(),
                results.get(i).oldPrice()==null?null:resolve(org,r.testId(),r.branchId(),Instant.now()).versionId());
        }
        return new Preview(id,true,results);
    }
    @Transactional
    public Map<String,Object> publish(UUID id) {
        UUID org=owner();
        var ops=jdbc.queryForList("select * from laboratory_price_operations where id=? and organization_id=? and actor_id=? for update",id,org,auth.currentUserId());
        if(ops.isEmpty()) throw new AuthorizationException("LAB_PREVIEW_NOT_FOUND","Preview not found");
        if(ops.getFirst().get("published_at")!=null) return Map.of("operationId",id,"published",true);
        if(((Timestamp)ops.getFirst().get("created_at")).toInstant().isBefore(Instant.now().minusSeconds(1800)))
            throw new BusinessValidationException("LAB_PREVIEW_EXPIRED","Preview expired; validate again");
        var rows=jdbc.query("select * from laboratory_price_operation_rows where operation_id=? order by test_id,row_number",
            (rs,n)->new Row(rs.getObject("test_id",UUID.class),rs.getObject("branch_id",UUID.class),rs.getBigDecimal("price"),
                rs.getBigDecimal("mrp"),rs.getBigDecimal("selling_price"),rs.getTimestamp("effective_from").toInstant(),
                rs.getString("reason"),rs.getObject("base_version_id",UUID.class)),id);
        lockTests(org,rows.stream().map(row -> row.testId()).toList());
        Set<String> scopes=new HashSet<>();
        for(Row row:rows) {
            var errors=validate(org,row,scopes);
            if(!errors.isEmpty()) throw new BusinessValidationException("LAB_PREVIEW_STALE",String.join("; ",errors));
            UUID effectiveBase=jdbc.queryForObject("""
                select effective_base_version_id from laboratory_price_operation_rows
                where operation_id=? and test_id=? and branch_id is not distinct from ?::uuid
                """,UUID.class,id,row.testId(),row.branchId());
            Effective current=resolve(org,row.testId(),row.branchId(),Instant.now());
            if(!Objects.equals(effectiveBase,current==null?null:current.versionId()))
                throw new BusinessValidationException("LAB_PREVIEW_STALE","Effective price changed; preview again");
        }
        for(Row r:rows) {
            Long next=jdbc.queryForObject("""
                select coalesce(max(version_number),0)+1 from service_price_versions where organization_id=?
                and service_kind='LAB_TEST' and service_id=? and branch_id is not distinct from ?::uuid
                """,Long.class,org,r.testId(),r.branchId());
            jdbc.update("""
                insert into service_price_versions(id,organization_id,branch_id,service_kind,service_id,price,mrp,selling_price,
                currency_code,effective_from,status,change_reason,created_by,created_at,updated_at,version_number,operation_id,lab_pricing)
                values(?,?,?,'LAB_TEST',?,?,?,?,'INR',?,'PUBLISHED',?,?,now(),now(),?,?,true)
                """,UUID.randomUUID(),org,r.branchId(),r.testId(),r.price(),r.mrp(),r.sellingPrice(),Timestamp.from(r.effectiveFrom()),
                r.reason(),auth.currentUserId(),next,id);
        }
        jdbc.update("update laboratory_price_operations set published_at=now() where id=?",id);
        audit.record(AuditService.AuditEntry.of("LABORATORY","PUBLISH_PRICING","LaboratoryPriceOperation",id).withOrganization(org));
        // The committed operation is the durable event source; a retrying scanner enqueues notifications separately.
        return Map.of("operationId",id,"published",true);
    }
    private void lockTests(UUID org,List<UUID> tests) {
        tests.stream().distinct().sorted().forEach(test->jdbc.queryForObject(
            "select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"lab-price:"+org+":"+test));
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> catalog(UUID branch, String search) {
        UUID org=auth.requireOrganizationId();
        if (!auth.hasRole("HOSPITAL_OWNER")) {
            auth.requireAnyRole("HOSPITAL_ADMIN", "RECEPTIONIST");
            UUID sessionBranch = auth.requireBranchId();
            if (branch != null && !branch.equals(sessionBranch))
                throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED", "Branch unavailable");
            branch = sessionBranch;
        }
        if(branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED","Branch unavailable");
        return jdbc.queryForList("""
            select t.*,category.name as category_name,sample.name as sample_type_name,
            v.id as latest_version_id,v.price as latest_price,v.selling_price,v.mrp,v.effective_from,
            current_price.id as current_version_id,coalesce(current_price.selling_price,current_price.price) as current_price,
            current_price.branch_id as effective_branch_id,current_price.effective_from as current_effective_from,
            coalesce(v.created_by,current_price.created_by) as last_published_by,
            case when v.effective_from>now() then coalesce(v.selling_price,v.price) end as scheduled_price,
            case when v.id is null and current_price.id is null then 'PRICING_PENDING'
              when v.effective_from>now() then 'SCHEDULED' when v.id is null then 'INHERITED' else 'CONFIGURED' end as pricing_status
            from lab_test_masters t left join lab_test_categories category on category.id=t.category_id and category.organization_id=t.organization_id
            left join sample_types sample on sample.id=t.sample_type_id
              and (sample.organization_id=t.organization_id or sample.organization_id is null)
            left join lateral
            (select * from service_price_versions p where p.organization_id=t.organization_id and p.service_id=t.id
             and p.service_kind='LAB_TEST' and p.branch_id is not distinct from ?::uuid and p.lab_pricing
             order by effective_from desc,created_at desc limit 1) v on true
            left join lateral
            (select * from service_price_versions p where p.organization_id=t.organization_id and p.service_id=t.id
             and p.service_kind='LAB_TEST' and (p.branch_id=?::uuid or p.branch_id is null)
             and p.effective_from<=now()
             order by case when p.branch_id is null then 1 else 0 end,effective_from desc,created_at desc limit 1) current_price on true
            where t.organization_id=? and t.status='ACTIVE' and t.deleted_at is null and (t.branch_id is null or t.branch_id is not distinct from ?::uuid)
            and (lower(t.name) like ? or lower(t.code) like ?) order by t.name
            """,branch,branch,org,branch,"%"+(search==null?"":search.toLowerCase(Locale.ROOT))+"%","%"+(search==null?"":search.toLowerCase(Locale.ROOT))+"%");
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> history(UUID test, UUID branch) {
        UUID org=owner();
        if (!Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from lab_test_masters where id=? and organization_id=? and (branch_id is null or branch_id is not distinct from ?::uuid)",
                Integer.class,test,org,branch)))
            throw new AuthorizationException("LAB_TEST_ACCESS_DENIED","Laboratory test is unavailable in your hospital");
        if (branch!=null && !Integer.valueOf(1).equals(jdbc.queryForObject(
                "select count(*) from branches where id=? and organization_id=?",Integer.class,branch,org)))
            throw new AuthorizationException("LAB_BRANCH_ACCESS_DENIED","Branch is unavailable in your hospital");
        return jdbc.queryForList("""
            select id,branch_id,price,mrp,selling_price,effective_from,version_number,change_reason,created_by,created_at,
            case when effective_from>now() then 'SCHEDULED' else 'PUBLISHED' end as temporal_status
            from service_price_versions where organization_id=? and service_kind='LAB_TEST' and service_id=?
            and branch_id is not distinct from ?::uuid and lab_pricing order by effective_from desc
            """,org,test,branch);
    }
}
