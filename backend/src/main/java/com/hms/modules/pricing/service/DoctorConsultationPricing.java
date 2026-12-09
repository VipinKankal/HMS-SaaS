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
                         Instant effectiveFrom, String reason, UUID baseVersionId, Integer followUpValidityDays,
                         Instant followUpEffectiveFrom, Instant newEffectiveTo, Instant followUpEffectiveTo) {
        public FeeRow(UUID doctorId, UUID branchId, BigDecimal newFee, BigDecimal followUpFee,
                Instant effectiveFrom, String reason, UUID baseVersionId, Integer followUpValidityDays,
                Instant followUpEffectiveFrom) {
            this(doctorId, branchId, newFee, followUpFee, effectiveFrom, reason, baseVersionId,
                    followUpValidityDays, followUpEffectiveFrom, null, null);
        }
        public FeeRow(UUID doctorId, UUID branchId, BigDecimal newFee, BigDecimal followUpFee,
                Instant effectiveFrom, String reason, UUID baseVersionId) {
            this(doctorId, branchId, newFee, followUpFee, effectiveFrom, reason, baseVersionId, 7, effectiveFrom,
                    null, null);
        }
        public FeeRow(UUID doctorId, UUID branchId, BigDecimal newFee, BigDecimal followUpFee,
                Instant effectiveFrom, String reason, UUID baseVersionId, Integer followUpValidityDays) {
            this(doctorId, branchId, newFee, followUpFee, effectiveFrom, reason, baseVersionId,
                    followUpValidityDays, effectiveFrom, null, null);
        }
    }
    public record Batch(String mode, List<FeeRow> rows) {}
    public record Revision(List<UUID> versionIds, String method, BigDecimal value, String target,
                           Instant effectiveFrom, String reason, Instant followUpEffectiveFrom) {
        public Revision(List<UUID> versionIds, String method, BigDecimal value, String target,
                Instant effectiveFrom, String reason) {
            this(versionIds, method, value, target, effectiveFrom, reason, effectiveFrom);
        }
    }
    public record RowResult(int row, FeeRow change, List<String> errors, BigDecimal previousNewFee,
                            BigDecimal previousFollowUpFee,long versionNumber) {
        public RowResult(int row,FeeRow change,List<String> errors) { this(row,change,errors,null,null,1); }
    }
    public record Preview(UUID operationId, boolean valid, List<RowResult> rows) {}
    public record Effective(UUID versionId, BigDecimal newFee, BigDecimal followUpFee, UUID branchId,
                            Instant effectiveFrom, long versionNumber, Integer followUpValidityDays,
                            UUID newVersionId, UUID followUpVersionId, Instant followUpEffectiveFrom,
                            Instant newEffectiveTo, Instant followUpEffectiveTo) {
        public Effective(UUID versionId, BigDecimal newFee, BigDecimal followUpFee, UUID branchId,
                Instant effectiveFrom, long versionNumber, Integer followUpValidityDays,
                UUID newVersionId, UUID followUpVersionId, Instant followUpEffectiveFrom) {
            this(versionId,newFee,followUpFee,branchId,effectiveFrom,versionNumber,followUpValidityDays,
                    newVersionId,followUpVersionId,followUpEffectiveFrom,null,null);
        }
        public Effective(UUID versionId, BigDecimal newFee, BigDecimal followUpFee, UUID branchId,
                Instant effectiveFrom, long versionNumber) {
            this(versionId, newFee, followUpFee, branchId, effectiveFrom, versionNumber, 7,
                    versionId, versionId, effectiveFrom, null, null);
        }
    }
    private record ResolvedType(UUID versionId, BigDecimal amount, UUID branchId, Instant effectiveFrom,
                                long versionNumber, Integer followUpValidityDays, Instant effectiveTo) {}
    public record DraftRow(UUID doctorId, UUID branchId, BigDecimal newFee, BigDecimal followUpFee,
                           Instant effectiveFrom, Instant newEffectiveTo, Instant followUpEffectiveFrom,
                           Instant followUpEffectiveTo, Integer followUpValidityDays, String reason,
                           UUID baseVersionId) {}
    public record Draft(UUID operationId, String mode, Instant createdAt, List<DraftRow> rows) {}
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
        ResolvedType newFee=resolveType(org,doctor,branch,at,false);
        ResolvedType followUpFee=resolveType(org,doctor,branch,at,true);
        if(newFee==null && followUpFee==null) return null;
        ResolvedType selectedNew=newFee==null?followUpFee:newFee;
        return new Effective(newFee==null?null:newFee.versionId(),
                newFee==null?null:newFee.amount(),followUpFee==null?null:followUpFee.amount(),
                selectedNew.branchId(),newFee==null?null:newFee.effectiveFrom(),selectedNew.versionNumber(),
                followUpFee==null?null:followUpFee.followUpValidityDays(),
                newFee==null?null:newFee.versionId(),followUpFee==null?null:followUpFee.versionId(),
                followUpFee==null?null:followUpFee.effectiveFrom(),
                newFee==null?null:newFee.effectiveTo(),followUpFee==null?null:followUpFee.effectiveTo());
    }

    private ResolvedType resolveType(UUID org, UUID doctor, UUID branch, Instant at, boolean followUp) {
        String consultationType=followUp?"FOLLOW_UP":"NEW";
        String amountColumn=followUp?"v.follow_up_price":"v.price";
        return jdbc.query("""
                select v.id,%s,v.branch_id,p.effective_from,v.version_number,v.follow_up_validity_days,p.effective_to
                from doctor_fee_effective_periods p
                join service_price_versions v on v.id=p.price_version_id
                where p.organization_id=? and p.doctor_id=? and p.consultation_type=?
                  and p.status='PUBLISHED' and p.effective_from<=?
                  and (p.effective_to is null or p.effective_to>?)
                  and (p.branch_id=? or p.branch_id is null)
                order by case when p.branch_id is null then 1 else 0 end,
                         p.effective_from desc,v.version_number desc limit 1
                """.formatted(amountColumn),
                (rs,n)->new ResolvedType(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getObject(3,UUID.class),
                        rs.getTimestamp(4).toInstant(),rs.getLong(5),rs.getInt(6),
                        rs.getTimestamp(7)==null?null:rs.getTimestamp(7).toInstant()),
                org,doctor,consultationType,ts(at),ts(at),branch)
                .stream().findFirst().orElse(null);
    }

    private Effective nextEffective(UUID org, UUID doctor, UUID branch, Instant at) {
        ResolvedType newFee=nextType(org,doctor,branch,at,false);
        ResolvedType followUpFee=nextType(org,doctor,branch,at,true);
        if(newFee==null && followUpFee==null) return null;
        ResolvedType selectedNew=newFee==null?followUpFee:newFee;
        return new Effective(newFee==null?null:newFee.versionId(),
                newFee==null?null:newFee.amount(),followUpFee==null?null:followUpFee.amount(),
                selectedNew.branchId(),newFee==null?null:newFee.effectiveFrom(),selectedNew.versionNumber(),
                followUpFee==null?null:followUpFee.followUpValidityDays(),
                newFee==null?null:newFee.versionId(),followUpFee==null?null:followUpFee.versionId(),
                followUpFee==null?null:followUpFee.effectiveFrom(),
                newFee==null?null:newFee.effectiveTo(),followUpFee==null?null:followUpFee.effectiveTo());
    }

    private ResolvedType nextType(UUID org, UUID doctor, UUID branch, Instant at, boolean followUp) {
        String consultationType=followUp?"FOLLOW_UP":"NEW";
        String amountColumn=followUp?"v.follow_up_price":"v.price";
        return jdbc.query("""
                select v.id,%s,v.branch_id,p.effective_from,v.version_number,v.follow_up_validity_days,p.effective_to
                from doctor_fee_effective_periods p
                join service_price_versions v on v.id=p.price_version_id
                where p.organization_id=? and p.doctor_id=? and p.consultation_type=?
                  and p.status='PUBLISHED' and p.effective_from>?
                  and (p.branch_id=? or p.branch_id is null)
                order by case when p.branch_id is null then 1 else 0 end,
                         p.effective_from,v.version_number desc limit 1
                """.formatted(amountColumn),
                (rs,n)->new ResolvedType(rs.getObject(1,UUID.class),rs.getBigDecimal(2),rs.getObject(3,UUID.class),
                        rs.getTimestamp(4).toInstant(),rs.getLong(5),rs.getInt(6),
                        rs.getTimestamp(7)==null?null:rs.getTimestamp(7).toInstant()),
                org,doctor,consultationType,ts(at),branch).stream().findFirst().orElse(null);
    }

    private UUID latest(UUID org, UUID doctor, UUID branch) {
        return jdbc.query("""
            select id from service_price_versions where organization_id=? and service_id=?
            and service_kind='DOCTOR_FEE' and follow_up_price is not null
            and branch_id is not distinct from ?::uuid order by version_number desc limit 1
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
            if(latest!=null && row.effectiveFrom()!=null && row.followUpEffectiveFrom()!=null) {
                var previous=jdbc.queryForMap("""
                    select price,follow_up_price,new_effective_from,follow_up_effective_from,
                           new_effective_to,follow_up_effective_to,follow_up_validity_days
                    from service_price_versions where id=?
                    """,latest);
                boolean newChanged=row.newFee()!=null && row.newFee().compareTo((BigDecimal)previous.get("price"))!=0;
                boolean newEndChanged=!Objects.equals(row.newEffectiveTo(),
                        previous.get("new_effective_to") instanceof Timestamp end ? end.toInstant() : null);
                if((newChanged || newEndChanged) && !row.effectiveFrom().isAfter(((Timestamp)previous.get("new_effective_from")).toInstant()))
                    errors.add("effectiveFrom: must be after the latest New Consultation price");
                boolean followUpChanged=row.followUpFee()!=null
                        && row.followUpFee().compareTo((BigDecimal)previous.get("follow_up_price"))!=0;
                boolean validityChanged=row.followUpValidityDays()!=null
                        && !row.followUpValidityDays().equals(((Number)previous.get("follow_up_validity_days")).intValue());
                boolean followUpEndChanged=!Objects.equals(row.followUpEffectiveTo(),
                        previous.get("follow_up_effective_to") instanceof Timestamp end ? end.toInstant() : null);
                if((followUpChanged || validityChanged || followUpEndChanged)
                        && !row.followUpEffectiveFrom().isAfter(((Timestamp)previous.get("follow_up_effective_from")).toInstant()))
                    errors.add("followUpEffectiveFrom: must be after the latest Follow-up price");
            }
        }
        if(!validMoney(row.newFee())) errors.add("newFee: enter a positive amount with at most 2 decimal places");
        if(!validMoney(row.followUpFee())) errors.add("followUpFee: enter a positive amount with at most 2 decimal places");
        if(row.followUpValidityDays()==null || row.followUpValidityDays()<0 || row.followUpValidityDays()>3650)
            errors.add("followUpValidityDays: enter a whole number from 0 to 3650");
        if(row.effectiveFrom()==null) errors.add("effectiveFrom: New Consultation effective date is required");
        if(row.followUpEffectiveFrom()==null) errors.add("followUpEffectiveFrom: Follow-up effective date is required");
        if(row.newEffectiveTo()!=null && row.effectiveFrom()!=null
                && !row.newEffectiveTo().isAfter(row.effectiveFrom()))
            errors.add("newEffectiveTo: must be after the New Consultation effective date");
        if(row.followUpEffectiveTo()!=null && row.followUpEffectiveFrom()!=null
                && !row.followUpEffectiveTo().isAfter(row.followUpEffectiveFrom()))
            errors.add("followUpEffectiveTo: must be after the Follow-up effective date");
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
                follow_up_fee,effective_from,reason,base_version_id,follow_up_validity_days,new_effective_from,
                follow_up_effective_from,new_effective_to,follow_up_effective_to)
                values(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """,id,result.row(),r.doctorId(),r.branchId(),r.newFee(),r.followUpFee(),
                ts(r.effectiveFrom().isAfter(r.followUpEffectiveFrom())?r.effectiveFrom():r.followUpEffectiveFrom()),
                r.reason(),r.baseVersionId(),r.followUpValidityDays(),ts(r.effectiveFrom()),
                ts(r.followUpEffectiveFrom()),r.newEffectiveTo()==null?null:ts(r.newEffectiveTo()),
                r.followUpEffectiveTo()==null?null:ts(r.followUpEffectiveTo()));
        }
        return new Preview(id,true,results);
    }

    @Transactional(readOnly=true)
    public List<Draft> drafts() {
        UUID org=owner();
        return jdbc.queryForList("""
                select id,mode,created_at from doctor_fee_operations
                where organization_id=? and status='DRAFT' order by created_at desc
                """,org).stream().map(operation -> {
            UUID id=(UUID)operation.get("id");
            return new Draft(id,(String)operation.get("mode"),
                    ((Timestamp)operation.get("created_at")).toInstant(),draftRows(id));
        }).toList();
    }

    @Transactional(readOnly=true)
    public Draft draft(UUID id) {
        UUID org=owner();
        var operations=jdbc.queryForList("""
                select id,mode,created_at from doctor_fee_operations
                where id=? and organization_id=? and status='DRAFT'
                """,id,org);
        if(operations.isEmpty()) throw new AuthorizationException("FEE_DRAFT_NOT_FOUND","Draft not found");
        var operation=operations.getFirst();
        return new Draft(id,(String)operation.get("mode"),
                ((Timestamp)operation.get("created_at")).toInstant(),draftRows(id));
    }

    private List<DraftRow> draftRows(UUID operationId) {
        return jdbc.query("""
                select doctor_id,branch_id,new_fee,follow_up_fee,new_effective_from,new_effective_to,
                       follow_up_effective_from,follow_up_effective_to,follow_up_validity_days,reason,base_version_id
                from doctor_fee_operation_rows where operation_id=? order by row_number
                """,(rs,n)->new DraftRow(rs.getObject("doctor_id",UUID.class),rs.getObject("branch_id",UUID.class),
                rs.getBigDecimal("new_fee"),rs.getBigDecimal("follow_up_fee"),
                rs.getTimestamp("new_effective_from").toInstant(),
                rs.getTimestamp("new_effective_to")==null?null:rs.getTimestamp("new_effective_to").toInstant(),
                rs.getTimestamp("follow_up_effective_from").toInstant(),
                rs.getTimestamp("follow_up_effective_to")==null?null:rs.getTimestamp("follow_up_effective_to").toInstant(),
                rs.getInt("follow_up_validity_days"),rs.getString("reason"),
                rs.getObject("base_version_id",UUID.class)),operationId);
    }

    @Transactional
    public Preview updateDraft(UUID id, Batch request) {
        UUID org=owner();
        var operation=jdbc.queryForList("""
                select id from doctor_fee_operations
                where id=? and organization_id=? and status='DRAFT' for update
                """,id,org);
        if(operation.isEmpty()) throw new AuthorizationException("FEE_DRAFT_NOT_FOUND","Draft not found");
        Preview replacement=preview(request);
        if(!replacement.valid()) return replacement;
        UUID temporaryId=replacement.operationId();
        jdbc.update("delete from doctor_fee_operation_rows where operation_id=?",id);
        jdbc.update("update doctor_fee_operation_rows set operation_id=? where operation_id=?",id,temporaryId);
        jdbc.update("update doctor_fee_operations set mode=? where id=?",request.mode(),id);
        jdbc.update("delete from doctor_fee_operations where id=?",temporaryId);
        return new Preview(id,true,replacement.rows());
    }

    @Transactional
    public Map<String,Object> publish(UUID id) {
        UUID org=owner();
        var operations=jdbc.queryForList("select * from doctor_fee_operations where id=? and organization_id=? for update",
                id,org);
        if(operations.isEmpty()) throw new AuthorizationException("FEE_PREVIEW_NOT_FOUND","Preview not found");
        var op=operations.getFirst();
        if(op.get("published_at")!=null) return Map.of("operationId",id,"published",true);
        List<FeeRow> rows=jdbc.query("select * from doctor_fee_operation_rows where operation_id=? order by doctor_id,row_number",
            (rs,n)->new FeeRow(rs.getObject("doctor_id",UUID.class),rs.getObject("branch_id",UUID.class),
                rs.getBigDecimal("new_fee"),rs.getBigDecimal("follow_up_fee"),rs.getTimestamp("new_effective_from").toInstant(),
                rs.getString("reason"),rs.getObject("base_version_id",UUID.class),rs.getInt("follow_up_validity_days"),
                rs.getTimestamp("follow_up_effective_from").toInstant(),
                rs.getTimestamp("new_effective_to")==null?null:rs.getTimestamp("new_effective_to").toInstant(),
                rs.getTimestamp("follow_up_effective_to")==null?null:rs.getTimestamp("follow_up_effective_to").toInstant()),id);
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
                    version_number,operation_id,previous_price,follow_up_validity_days,new_effective_from,
                    follow_up_effective_from,new_effective_to,follow_up_effective_to)
                values(?,?,?,'DOCTOR_FEE',?,?,?,'INR',?,'PUBLISHED',?,?,now(),now(),?,?,
                (select price from service_price_versions where id=?),?,?,?,?,?)
                """,version,org,row.branchId(),row.doctorId(),row.newFee(),row.followUpFee(),
                ts(row.effectiveFrom().isAfter(row.followUpEffectiveFrom())?row.effectiveFrom():row.followUpEffectiveFrom()),
                row.reason(),auth.currentUserId(),next,id,row.baseVersionId(),row.followUpValidityDays(),
                ts(row.effectiveFrom()),ts(row.followUpEffectiveFrom()),
                row.newEffectiveTo()==null?null:ts(row.newEffectiveTo()),
                row.followUpEffectiveTo()==null?null:ts(row.followUpEffectiveTo()));
            if (row.baseVersionId()==null) {
                insertEffectivePeriod(org,row.branchId(),row.doctorId(),version,"NEW",
                        row.effectiveFrom(),row.newEffectiveTo());
                insertEffectivePeriod(org,row.branchId(),row.doctorId(),version,"FOLLOW_UP",
                        row.followUpEffectiveFrom(),row.followUpEffectiveTo());
            } else {
                var previous=jdbc.queryForMap("""
                    select price,follow_up_price,new_effective_from,follow_up_effective_from,
                           new_effective_to,follow_up_effective_to,follow_up_validity_days
                    from service_price_versions where id=?
                    """,row.baseVersionId());
                boolean newChanged=row.newFee().compareTo((BigDecimal)previous.get("price"))!=0
                        || !row.effectiveFrom().equals(((Timestamp)previous.get("new_effective_from")).toInstant())
                        || !Objects.equals(row.newEffectiveTo(),
                            previous.get("new_effective_to") instanceof Timestamp end ? end.toInstant() : null);
                boolean followUpChanged=row.followUpFee().compareTo((BigDecimal)previous.get("follow_up_price"))!=0
                        || !row.followUpEffectiveFrom().equals(((Timestamp)previous.get("follow_up_effective_from")).toInstant())
                        || !Objects.equals(row.followUpEffectiveTo(),
                            previous.get("follow_up_effective_to") instanceof Timestamp end ? end.toInstant() : null)
                        || !row.followUpValidityDays().equals(((Number)previous.get("follow_up_validity_days")).intValue());
                if (newChanged) insertEffectivePeriod(org,row.branchId(),row.doctorId(),version,"NEW",
                        row.effectiveFrom(),row.newEffectiveTo());
                if (followUpChanged) insertEffectivePeriod(org,row.branchId(),row.doctorId(),version,"FOLLOW_UP",
                        row.followUpEffectiveFrom(),row.followUpEffectiveTo());
            }
            audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("PRICING","DOCTOR_FEES_PUBLISHED",
                    "ServicePriceVersion",version).withOrganization(org));
        }
        jdbc.update("update doctor_fee_operations set published_at=now(),status='PUBLISHED' where id=?",id);
        notifications.published(org,id,rows);
        return Map.of("operationId",id,"published",true,"count",rows.size());
    }

    private void insertEffectivePeriod(UUID org, UUID branch, UUID doctor, UUID version,
            String consultationType, Instant start, Instant requestedEnd) {
        var existingStarts=jdbc.queryForList("""
                select effective_from from doctor_fee_effective_periods
                where organization_id=? and doctor_id=? and branch_id is not distinct from ?::uuid
                  and consultation_type=? and status='PUBLISHED' and effective_from=?
                for update
                """,org,doctor,branch,consultationType,ts(start));
        if(!existingStarts.isEmpty())
            throw new BusinessValidationException("FEE_EFFECTIVE_PERIOD_CONFLICT",
                    "A published price already starts at this effective date");
        var previous=jdbc.queryForList("""
                select id,effective_from,effective_to from doctor_fee_effective_periods
                where organization_id=? and doctor_id=? and branch_id is not distinct from ?::uuid
                  and consultation_type=? and status='PUBLISHED' and effective_from<?
                order by effective_from desc limit 1 for update
                """,org,doctor,branch,consultationType,ts(start));
        var next=jdbc.queryForList("""
                select effective_from from doctor_fee_effective_periods
                where organization_id=? and doctor_id=? and branch_id is not distinct from ?::uuid
                  and consultation_type=? and status='PUBLISHED' and effective_from>?
                order by effective_from limit 1
                """,org,doctor,branch,consultationType,ts(start));
        Instant end=requestedEnd;
        if(!next.isEmpty()) {
            Instant nextStart=((Timestamp)next.getFirst().get("effective_from")).toInstant();
            if(end==null || nextStart.isBefore(end)) end=nextStart;
        }
        if(end!=null && !end.isAfter(start))
            throw new BusinessValidationException("FEE_EFFECTIVE_PERIOD_INVALID",
                    "Effective-to must be after effective-from");
        if(!previous.isEmpty()) {
            var old=previous.getFirst();
            Timestamp oldEnd=(Timestamp)old.get("effective_to");
            if(oldEnd==null || oldEnd.toInstant().isAfter(start))
                jdbc.update("update doctor_fee_effective_periods set effective_to=? where id=?",
                        ts(start),old.get("id"));
        }
        jdbc.update("""
                insert into doctor_fee_effective_periods(id,organization_id,branch_id,branch_scope_id,
                    doctor_id,price_version_id,consultation_type,effective_from,effective_to,status,created_by)
                values(?,?,?,?,?,?,?,?,?,'PUBLISHED',?)
                """,UUID.randomUUID(),org,branch,branch==null
                ?UUID.fromString("00000000-0000-0000-0000-000000000000"):branch,
                doctor,version,consultationType,ts(start),end==null?null:ts(end),auth.currentUserId());
    }

    @Transactional
    public Map<String,Object> deactivate(UUID versionId, String consultationType) {
        UUID org=owner();
        if(consultationType!=null && !Set.of("NEW","FOLLOW_UP").contains(consultationType))
            throw new BusinessValidationException("FEE_TYPE_INVALID","Choose NEW or FOLLOW_UP");
        var versions=jdbc.queryForList("""
                select id,service_id,branch_id from service_price_versions
                where id=? and organization_id=? and service_kind='DOCTOR_FEE' and follow_up_price is not null
                """,versionId,org);
        if(versions.isEmpty()) throw new AuthorizationException("FEE_VERSION_ACCESS_DENIED","Fee version not found");
        var periods=jdbc.queryForList("""
                select id,doctor_id,branch_id,consultation_type,effective_from
                from doctor_fee_effective_periods
                where price_version_id=? and organization_id=? and status='PUBLISHED'
                  and effective_from>now() and (?::varchar is null or consultation_type=?)
                for update
                """,versionId,org,consultationType,consultationType);
        if(periods.isEmpty()) throw new BusinessValidationException("FEE_DEACTIVATION_NOT_AVAILABLE",
                "Only future published pricing can be deactivated");
        for(var period:periods) {
            UUID doctor=(UUID)period.get("doctor_id");
            UUID branch=(UUID)period.get("branch_id");
            String type=(String)period.get("consultation_type");
            Instant start=((Timestamp)period.get("effective_from")).toInstant();
            jdbc.update("update doctor_fee_effective_periods set status='INACTIVE' where id=?",
                    period.get("id"));
            var previous=jdbc.queryForList("""
                    select p.id,case when p.consultation_type='NEW' then v.new_effective_to
                                    else v.follow_up_effective_to end as configured_end
                    from doctor_fee_effective_periods p
                    join service_price_versions v on v.id=p.price_version_id
                    where p.organization_id=? and p.doctor_id=? and p.branch_id is not distinct from ?::uuid
                      and p.consultation_type=? and p.status='PUBLISHED' and p.effective_to=?
                    order by p.effective_from desc limit 1 for update of p
                    """,org,doctor,branch,type,ts(start));
            if(!previous.isEmpty()) {
                var next=jdbc.queryForList("""
                        select effective_from from doctor_fee_effective_periods
                        where organization_id=? and doctor_id=? and branch_id is not distinct from ?::uuid
                          and consultation_type=? and status='PUBLISHED' and effective_from>?
                        order by effective_from limit 1
                        """,org,doctor,branch,type,ts(start));
                Instant end=previous.getFirst().get("configured_end") instanceof Timestamp configured
                        ? configured.toInstant() : null;
                if(!next.isEmpty()) {
                    Instant nextStart=((Timestamp)next.getFirst().get("effective_from")).toInstant();
                    if(end==null || nextStart.isBefore(end)) end=nextStart;
                }
                jdbc.update("update doctor_fee_effective_periods set effective_to=? where id=?",
                        end==null?null:ts(end),previous.getFirst().get("id"));
            }
        }
        int changed=periods.size();
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry
                .of("PRICING","DOCTOR_FEES_DEACTIVATED","ServicePriceVersion",versionId)
                .withOrganization(org));
        return Map.of("versionId",versionId,"deactivatedPeriods",changed);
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
            Instant now=Instant.now();
            Effective effective=resolve(org,d,b,now);
            Effective scheduled=nextEffective(org,d,b,now);
            doctor.put("pricingStatus",effective!=null?"CONFIGURED":scheduled!=null
                    ?"SCHEDULED":"PENDING_FEE_SETUP");
            doctor.put("effective",effective);
            doctor.put("scheduled",scheduled);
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
            case
             when exists(select 1 from doctor_fee_effective_periods p
               where p.price_version_id=v.id and p.status='PUBLISHED' and p.effective_from<=now()
                 and (p.effective_to is null or p.effective_to>now())) then 'ACTIVE'
             when exists(select 1 from doctor_fee_effective_periods p
               where p.price_version_id=v.id and p.status='PUBLISHED' and p.effective_from>now()) then 'SCHEDULED'
             when exists(select 1 from doctor_fee_effective_periods p
               where p.price_version_id=v.id and p.status='INACTIVE')
               and not exists(select 1 from doctor_fee_effective_periods p
                 where p.price_version_id=v.id and p.status='PUBLISHED') then 'INACTIVE'
             else 'SUPERSEDED' end as derived_status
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
            Instant newEffectiveFrom=request.effectiveFrom();
            Instant followUpEffectiveFrom=request.followUpEffectiveFrom()==null?request.effectiveFrom():request.followUpEffectiveFrom();
            if("FOLLOW_UP".equals(request.target())) newEffectiveFrom=((Timestamp)v.get("new_effective_from")).toInstant();
            if("NEW".equals(request.target())) followUpEffectiveFrom=((Timestamp)v.get("follow_up_effective_from")).toInstant();
            rows.add(new FeeRow((UUID)v.get("service_id"),(UUID)v.get("branch_id"),
                "FOLLOW_UP".equals(request.target())?newFee:revise(newFee,request.method(),request.value()),
                "NEW".equals(request.target())?follow:revise(follow,request.method(),request.value()),
                newEffectiveFrom,request.reason(),id,((Number)v.get("follow_up_validity_days")).intValue(),
                followUpEffectiveFrom,
                v.get("new_effective_to") instanceof Timestamp newEnd ? newEnd.toInstant() : null,
                v.get("follow_up_effective_to") instanceof Timestamp followEnd ? followEnd.toInstant() : null));
        }
        return preview(new Batch("REVISION",rows));
    }
}
