package com.hms.modules.ipd.service;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.entity.FacilitySetupBatch;
import com.hms.security.AuthorizationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class FacilitySetupService {
    public record Requirement(String key, String label, long count, boolean complete) {}
    public record Setup(UUID setupId, UUID branchId, String setupStatus, Instant completedAt,
                        UUID completedBy, List<Requirement> requirements,
                        List<String> unmetRequirements, boolean canComplete) {}
    private record Batch(UUID id, UUID branchId, String status, UUID createdBy,
                         Instant completedAt, UUID completedBy) {}

    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final AuditService audit;

    @PersistenceContext
    private EntityManager entityManager;

    public FacilitySetupService(JdbcTemplate jdbc, AuthorizationService auth, AuditService audit) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Setup get() {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID branchId = auth.requireBranchId();
        UUID userId = auth.currentUserId();
        Batch batch = findOpen(branchId, userId, false);
        if (batch == null) batch = findLatestCompleted(branchId);
        return batch == null ? notStarted(branchId) : evaluate(batch);
    }

    @Transactional
    public void completeAutomaticallyIfReady(UUID setupId) {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID branchId = auth.requireBranchId();
        UUID userId = auth.currentUserId();
        Batch batch = findOpen(branchId, userId, true);
        if (batch == null || !batch.id().equals(setupId)) return;

        entityManager.flush();
        Setup current = evaluate(batch);
        if (!current.canComplete()) return;

        Instant now = Instant.now();
        int updated = jdbc.update("""
                update facility_setup_batches
                set setup_status = ?, completed_at = ?, completed_by = ?, updated_at = ?
                where id = ? and branch_id = ? and created_by = ? and setup_status = ?
                """, FacilitySetupBatch.SETUP_COMPLETED, Timestamp.from(now), userId,
                Timestamp.from(now), batch.id(), branchId,
                userId, FacilitySetupBatch.IN_PROGRESS);
        if (updated != 1) {
            throw new ConflictException("FACILITY_SETUP_CHANGED", "Facility setup changed; refresh and try again");
        }
        audit.record(AuditService.AuditEntry.of("IPD", "FACILITY_SETUP_COMPLETED",
                        "FacilitySetupBatch", batch.id())
                .withSnapshot(Map.of("setupStatus", FacilitySetupBatch.IN_PROGRESS),
                        Map.of("setupStatus", FacilitySetupBatch.SETUP_COMPLETED,
                                "completedAt", now, "completedBy", userId)));
    }

    @Transactional
    public Setup complete() {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID branchId = auth.requireBranchId();
        UUID userId = auth.currentUserId();
        Batch open = findOpen(branchId, userId, true);
        if (open == null) {
            Batch completed = findLatestCompleted(branchId);
            return completed == null ? notStarted(branchId) : evaluate(completed);
        }
        entityManager.flush();
        Setup current = evaluate(open);
        if (!current.canComplete()) {
            return current;
        }
        Instant now = Instant.now();
        int updated = jdbc.update("""
                update facility_setup_batches
                set setup_status = ?, completed_at = ?, completed_by = ?, updated_at = ?
                where id = ? and branch_id = ? and created_by = ? and setup_status = ?
                """, FacilitySetupBatch.SETUP_COMPLETED, Timestamp.from(now), userId,
                Timestamp.from(now), open.id(), branchId,
                userId, FacilitySetupBatch.IN_PROGRESS);
        if (updated != 1) {
            throw new ConflictException("FACILITY_SETUP_CHANGED", "Facility setup changed; refresh and try again");
        }
        audit.record(AuditService.AuditEntry.of("IPD", "FACILITY_SETUP_COMPLETED",
                        "FacilitySetupBatch", open.id())
                .withSnapshot(Map.of("setupStatus", FacilitySetupBatch.IN_PROGRESS),
                        Map.of("setupStatus", FacilitySetupBatch.SETUP_COMPLETED,
                                "completedAt", now, "completedBy", userId)));
        return evaluate(new Batch(open.id(), branchId, FacilitySetupBatch.SETUP_COMPLETED,
                userId, now, userId));
    }

    @Transactional
    public UUID beginWrite() {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID branchId = auth.requireBranchId();
        UUID userId = auth.currentUserId();
        Batch batch = findOpen(branchId, userId, true);
        if (batch != null) return batch.id();

        Instant now = Instant.now();
        jdbc.update("""
                insert into facility_setup_batches
                    (id, branch_id, setup_status, created_by, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?)
                on conflict (branch_id, created_by) where setup_status = 'IN_PROGRESS' do nothing
                """, UUID.randomUUID(), branchId, FacilitySetupBatch.IN_PROGRESS, userId,
                Timestamp.from(now), Timestamp.from(now));
        batch = findOpen(branchId, userId, true);
        if (batch == null) throw new IllegalStateException("Unable to initialize facility setup batch");
        return batch.id();
    }

    @Transactional(readOnly = true)
    public boolean isCompleted(UUID setupId) {
        if (setupId == null) return true;
        Integer completed = jdbc.queryForObject("""
                select count(*) from facility_setup_batches
                where id = ? and setup_status = ?
                """, Integer.class, setupId, FacilitySetupBatch.SETUP_COMPLETED);
        return completed != null && completed > 0;
    }

    public UUID visibleCreator(UUID branchId, boolean allowAdminDraft) {
        if (allowAdminDraft && auth.hasRole("HOSPITAL_ADMIN")) return auth.currentUserId();
        return null;
    }

    @Transactional(readOnly = true)
    public void requireRecordVisible(UUID setupId, UUID createdBy) {
        if (setupId == null || isCompleted(setupId)) return;
        if (auth.hasRole("HOSPITAL_ADMIN")
                && auth.currentUserId() != null
                && auth.currentUserId().equals(createdBy)
                && isOwnOpenBatch(setupId, auth.requireBranchId(), auth.currentUserId())) return;
        throw new ResourceNotFoundException("FACILITY_RECORD_NOT_FOUND", "Facility record not found");
    }

    private boolean isOwnOpenBatch(UUID setupId, UUID branchId, UUID userId) {
        Integer visible = jdbc.queryForObject("""
                select count(*) from facility_setup_batches
                where id = ? and branch_id = ? and created_by = ? and setup_status = ?
                """, Integer.class, setupId, branchId, userId, FacilitySetupBatch.IN_PROGRESS);
        return visible != null && visible > 0;
    }

    private Batch findOpen(UUID branchId, UUID userId, boolean lock) {
        String sql = """
                select id, branch_id, setup_status, created_by, completed_at, completed_by
                from facility_setup_batches
                where branch_id = ? and created_by = ? and setup_status = ?
                order by created_at desc
                limit 1
                """ + (lock ? " for update" : "");
        List<Batch> rows = jdbc.query(sql, (rs, row) -> new Batch(
                rs.getObject("id", UUID.class),
                rs.getObject("branch_id", UUID.class),
                rs.getString("setup_status"),
                rs.getObject("created_by", UUID.class),
                rs.getTimestamp("completed_at") == null ? null : rs.getTimestamp("completed_at").toInstant(),
                rs.getObject("completed_by", UUID.class)),
                branchId, userId, FacilitySetupBatch.IN_PROGRESS);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Batch findLatestCompleted(UUID branchId) {
        List<Batch> rows = jdbc.query("""
                select id, branch_id, setup_status, created_by, completed_at, completed_by
                from facility_setup_batches
                where branch_id = ? and setup_status = ?
                order by completed_at desc
                limit 1
                """, (rs, row) -> new Batch(
                rs.getObject("id", UUID.class),
                rs.getObject("branch_id", UUID.class),
                rs.getString("setup_status"),
                rs.getObject("created_by", UUID.class),
                rs.getTimestamp("completed_at") == null ? null : rs.getTimestamp("completed_at").toInstant(),
                rs.getObject("completed_by", UUID.class)),
                branchId, FacilitySetupBatch.SETUP_COMPLETED);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Setup notStarted(UUID branchId) {
        List<Requirement> requirements = List.of(
                new Requirement("ward", "At least one ward", 0, false),
                new Requirement("room", "At least one room", 0, false),
                new Requirement("bed", "At least one available bed", 0, false));
        return new Setup(null, branchId, "NOT_STARTED", null, null, requirements,
                requirements.stream().map(requirement -> requirement.label()).toList(), false);
    }

    private Setup evaluate(Batch batch) {
        UUID setupId = batch.id();
        UUID branchId = batch.branchId();
        long wards = scalar("""
                select count(distinct w.id) from wards w
                where w.branch_id = ? and w.deleted_at is null and w.status = 'ACTIVE'
                  and (w.facility_setup_id = ?
                    or exists (select 1 from rooms r where r.facility_setup_id = ? and r.ward_id = w.id)
                    or exists (select 1 from beds d where d.facility_setup_id = ? and d.ward_id = w.id))
                """, branchId, setupId, setupId, setupId);
        long rooms = scalar("""
                select count(distinct r.id) from rooms r
                where r.branch_id = ? and r.deleted_at is null and r.status = 'ACTIVE'
                  and (r.facility_setup_id = ?
                    or exists (select 1 from beds d where d.facility_setup_id = ? and d.room_id = r.id))
                """, branchId, setupId, setupId);
        long beds = scalar("""
                select count(*) from beds d where d.branch_id = ? and d.facility_setup_id = ?
                  and d.deleted_at is null and d.active = true and d.status = 'AVAILABLE'
                """, branchId, setupId);
        long invalidRooms = scalar("""
                select count(*) from rooms r
                left join wards w on w.id = r.ward_id
                left join facility_setup_batches fw on fw.id = w.facility_setup_id
                where r.branch_id = ? and r.facility_setup_id = ? and r.deleted_at is null
                  and r.status = 'ACTIVE'
                  and (w.id is null or w.branch_id <> r.branch_id or w.deleted_at is not null
                    or w.status <> 'ACTIVE'
                    or (w.facility_setup_id is not null and fw.setup_status <> 'SETUP_COMPLETED'
                        and w.facility_setup_id <> ?))
                """, branchId, setupId, setupId);
        long invalidBeds = scalar("""
                select count(*) from beds b
                left join rooms r on r.id = b.room_id
                left join wards w on w.id = b.ward_id
                left join facility_setup_batches fr on fr.id = r.facility_setup_id
                left join facility_setup_batches fw on fw.id = w.facility_setup_id
                where b.branch_id = ? and b.facility_setup_id = ? and b.deleted_at is null
                  and b.active = true
                  and (r.id is null or w.id is null or r.branch_id <> b.branch_id
                    or w.branch_id <> b.branch_id or r.ward_id <> b.ward_id
                    or r.deleted_at is not null or r.status <> 'ACTIVE'
                    or w.deleted_at is not null or w.status <> 'ACTIVE'
                    or (r.facility_setup_id is not null and fr.setup_status <> 'SETUP_COMPLETED'
                        and r.facility_setup_id <> ?)
                    or (w.facility_setup_id is not null and fw.setup_status <> 'SETUP_COMPLETED'
                        and w.facility_setup_id <> ?))
                """, branchId, setupId, setupId, setupId);
        long overCapacity = scalar("""
                select count(*) from rooms r
                where r.branch_id = ? and r.deleted_at is null and r.capacity is not null
                  and (r.facility_setup_id = ? or exists (
                       select 1 from beds d where d.facility_setup_id = ? and d.room_id = r.id))
                  and (select count(*) from beds d where d.room_id = r.id and d.deleted_at is null) > r.capacity
                """, branchId, setupId, setupId);
        long duplicateBedNumbers = scalar("""
                select count(*) from (
                    select b.branch_id, lower(b.bed_number) from beds b
                    where b.branch_id = ? and b.deleted_at is null
                    group by b.branch_id, lower(b.bed_number)
                    having count(*) > 1 and bool_or(b.facility_setup_id = ?)
                ) duplicates
                """, branchId, setupId);
        List<Requirement> requirements = List.of(
                new Requirement("ward", "At least one active ward", wards, wards > 0),
                new Requirement("room", "At least one active room", rooms, rooms > 0),
                new Requirement("bed", "At least one available bed", beds, beds > 0),
                new Requirement("room_placement", "Rooms linked to an active ward", invalidRooms,
                        invalidRooms == 0),
                new Requirement("bed_placement", "Beds linked to matching active ward and room", invalidBeds,
                        invalidBeds == 0),
                new Requirement("room_capacity", "Room capacity is not exceeded", overCapacity,
                        overCapacity == 0),
                new Requirement("bed_numbers", "Bed numbers are unique", duplicateBedNumbers,
                        duplicateBedNumbers == 0));
        List<String> unmet = requirements.stream().filter(r -> !r.complete())
                .map(requirement -> requirement.label()).toList();
        boolean canComplete = FacilitySetupBatch.IN_PROGRESS.equals(batch.status()) && unmet.isEmpty();
        return new Setup(setupId, branchId, batch.status(), batch.completedAt(), batch.completedBy(),
                requirements, unmet, canComplete);
    }

    private long scalar(String sql, Object... args) {
        Long result = jdbc.queryForObject(sql, Long.class, args);
        return result == null ? 0 : result;
    }
}
