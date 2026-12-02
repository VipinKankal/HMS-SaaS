package com.hms.modules.ipd.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

import com.hms.modules.ipd.entity.Bed;
public interface BedRepository extends JpaRepository<Bed, UUID> {
    long countByRoomId(UUID roomId);
    long countByRoomIdAndStatus(UUID roomId, String status);
    long countByRoomIdAndDeletedAtIsNull(UUID roomId);
    long countByRoomIdAndStatusAndDeletedAtIsNull(UUID roomId, String status);
    long countByWardId(UUID wardId);
    long countByWardIdAndDeletedAtIsNull(UUID wardId);
    long countByWardIdAndStatusAndDeletedAtIsNull(UUID wardId, String status);
    boolean existsByRoomId(UUID roomId);
    boolean existsByRoomIdAndDeletedAtIsNull(UUID roomId);


    Page<Bed> findByRoomId(UUID roomId, Pageable pageable);

    Page<Bed> findByRoomIdAndStatus(UUID roomId, String status, Pageable pageable);

    Page<Bed> findByWardId(UUID wardId, Pageable pageable);

    Page<Bed> findByWardIdAndStatus(UUID wardId, String status, Pageable pageable);

    Page<Bed> findByStatus(String status, Pageable pageable);

    boolean existsByRoomIdAndBedNumberIgnoreCase(UUID roomId, String bedNumber);

    boolean existsByRoomIdAndBedNumberIgnoreCaseAndIdNot(UUID roomId, String bedNumber, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bed b where b.id = :id")
    Optional<Bed> findForUpdate(@Param("id") UUID id);

    @Query("select count(b) > 0 from Bed b where b.branchId = :branch and lower(trim(b.bedNumber)) = lower(:number) and (:excluded is null or b.id <> :excluded)")
    boolean numberExists(@Param("branch") UUID branch, @Param("number") String number, @Param("excluded") UUID excluded);

    @Query("""
            select b from Bed b
            where b.organizationId = :org and b.branchId = :branch
              and (:ward is null or b.wardId = :ward)
              and (:room is null or b.roomId = :room)
              and (b.facilitySetupId is null
                   or exists (select fs.id from FacilitySetupBatch fs
                              where fs.id = b.facilitySetupId and fs.setupStatus = 'SETUP_COMPLETED')
                   or (:createdBy is not null and b.createdBy = :createdBy))
              and (:status is null or b.status = :status)
              and (:type is null or b.bedType = :type)
              and (:active is null or b.active = :active)
              and (:configurationStatus = 'ALL'
                   or (:configurationStatus = 'ARCHIVED' and b.deletedAt is not null)
                   or (:configurationStatus = 'ACTIVE' and b.deletedAt is null and b.active = true)
                   or (:configurationStatus = 'INACTIVE' and b.deletedAt is null and b.active = false))
              and (cast(:search as string) is null
                   or locate(lower(cast(:search as string)), lower(b.bedNumber)) > 0)
            """)
    Page<Bed> searchInventory(@Param("org") UUID org, @Param("branch") UUID branch,
            @Param("ward") UUID ward, @Param("room") UUID room, @Param("status") String status,
            @Param("type") String type, @Param("active") Boolean active,
            @Param("configurationStatus") String configurationStatus,
            @Param("search") String search, @Param("createdBy") UUID createdBy, Pageable pageable);

    @Query(value = """
            select d.* from beds d
            left join rooms r on r.id = d.room_id and r.branch_id = d.branch_id
            left join wards w on w.id = d.ward_id and w.branch_id = d.branch_id
            where d.organization_id = :org and d.branch_id = :branch
              and d.deleted_at is null and d.active = true and d.status = 'AVAILABLE'
              and w.id is not null and w.deleted_at is null and w.status = 'ACTIVE'
              and (d.room_id is null or (r.id is not null and r.deleted_at is null and r.status = 'ACTIVE'))
              and (:room is null or d.room_id = :room)
              and (:ward is null or d.ward_id = :ward)
              and (d.facility_setup_id is null or exists (
                  select 1 from facility_setup_batches fs
                  where fs.id = d.facility_setup_id and fs.setup_status = 'SETUP_COMPLETED'))
              and (
                  exists (select 1 from service_price_versions p
                          where p.organization_id = d.organization_id and p.service_kind = 'IPD_BED'
                            and p.service_id = d.id and p.ipd_pricing and p.effective_from <= :at
                            and (p.branch_id = d.branch_id or p.branch_id is null))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_BED'
                               and p.ipd_pricing and p.ipd_category_pricing
                               and p.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type) || ':' || upper(d.bed_type)
                               and p.effective_from <= :at and (p.branch_id = d.branch_id or p.branch_id is null))
                  or (not exists (select 1 from service_price_versions exact
                                  where exact.organization_id = d.organization_id and exact.service_kind = 'IPD_BED'
                                    and exact.ipd_pricing and exact.ipd_category_pricing
                                    and exact.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type) || ':' || upper(d.bed_type)
                                    and exact.effective_from <= :at and (exact.branch_id = d.branch_id or exact.branch_id is null))
                      and exists (select 1 from service_price_versions legacy
                                  where legacy.organization_id = d.organization_id and legacy.service_kind = 'IPD_BED'
                                    and legacy.ipd_pricing and legacy.ipd_category_pricing
                                    and legacy.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(d.bed_type)
                                    and legacy.effective_from <= :at and (legacy.branch_id = d.branch_id or legacy.branch_id is null)
                                    and (select count(distinct upper(rlegacy.room_type))
                                         from beds dlegacy join rooms rlegacy on rlegacy.id=dlegacy.room_id
                                         where dlegacy.organization_id=d.organization_id and dlegacy.branch_id=d.branch_id
                                           and dlegacy.ward_id=d.ward_id and dlegacy.deleted_at is null
                                           and rlegacy.deleted_at is null and upper(dlegacy.bed_type)=upper(d.bed_type))=1))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_ROOM'
                               and p.service_id = r.id and p.ipd_pricing and p.effective_from <= :at
                               and (p.branch_id = d.branch_id or p.branch_id is null))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_ROOM'
                               and p.ipd_pricing and p.ipd_category_pricing
                               and p.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type)
                               and p.effective_from <= :at and (p.branch_id = d.branch_id or p.branch_id is null))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_WARD'
                               and p.service_id = w.id and p.ipd_pricing and p.effective_from <= :at
                               and (p.branch_id = d.branch_id or p.branch_id is null))
              )
            order by d.bed_number asc
            """, countQuery = """
            select count(*) from beds d
            left join rooms r on r.id = d.room_id and r.branch_id = d.branch_id
            left join wards w on w.id = d.ward_id and w.branch_id = d.branch_id
            where d.organization_id = :org and d.branch_id = :branch
              and d.deleted_at is null and d.active = true and d.status = 'AVAILABLE'
              and w.id is not null and w.deleted_at is null and w.status = 'ACTIVE'
              and (d.room_id is null or (r.id is not null and r.deleted_at is null and r.status = 'ACTIVE'))
              and (:room is null or d.room_id = :room)
              and (:ward is null or d.ward_id = :ward)
              and (d.facility_setup_id is null or exists (
                  select 1 from facility_setup_batches fs
                  where fs.id = d.facility_setup_id and fs.setup_status = 'SETUP_COMPLETED'))
              and (
                  exists (select 1 from service_price_versions p
                          where p.organization_id = d.organization_id and p.service_kind = 'IPD_BED'
                            and p.service_id = d.id and p.ipd_pricing and p.effective_from <= :at
                            and (p.branch_id = d.branch_id or p.branch_id is null))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_BED'
                               and p.ipd_pricing and p.ipd_category_pricing
                               and p.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type) || ':' || upper(d.bed_type)
                               and p.effective_from <= :at and (p.branch_id = d.branch_id or p.branch_id is null))
                  or (not exists (select 1 from service_price_versions exact
                                  where exact.organization_id = d.organization_id and exact.service_kind = 'IPD_BED'
                                    and exact.ipd_pricing and exact.ipd_category_pricing
                                    and exact.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type) || ':' || upper(d.bed_type)
                                    and exact.effective_from <= :at and (exact.branch_id = d.branch_id or exact.branch_id is null))
                      and exists (select 1 from service_price_versions legacy
                                  where legacy.organization_id = d.organization_id and legacy.service_kind = 'IPD_BED'
                                    and legacy.ipd_pricing and legacy.ipd_category_pricing
                                    and legacy.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(d.bed_type)
                                    and legacy.effective_from <= :at and (legacy.branch_id = d.branch_id or legacy.branch_id is null)
                                    and (select count(distinct upper(rlegacy.room_type))
                                         from beds dlegacy join rooms rlegacy on rlegacy.id=dlegacy.room_id
                                         where dlegacy.organization_id=d.organization_id and dlegacy.branch_id=d.branch_id
                                           and dlegacy.ward_id=d.ward_id and dlegacy.deleted_at is null
                                           and rlegacy.deleted_at is null and upper(dlegacy.bed_type)=upper(d.bed_type))=1))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_ROOM'
                               and p.service_id = r.id and p.ipd_pricing and p.effective_from <= :at
                               and (p.branch_id = d.branch_id or p.branch_id is null))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_ROOM'
                               and p.ipd_pricing and p.ipd_category_pricing
                               and p.ipd_pricing_category_key = d.branch_id::varchar || ':' || d.ward_id::varchar || ':' || upper(r.room_type)
                               and p.effective_from <= :at and (p.branch_id = d.branch_id or p.branch_id is null))
                  or exists (select 1 from service_price_versions p
                             where p.organization_id = d.organization_id and p.service_kind = 'IPD_WARD'
                               and p.service_id = w.id and p.ipd_pricing and p.effective_from <= :at
                               and (p.branch_id = d.branch_id or p.branch_id is null))
              )
            """, nativeQuery = true)
    Page<Bed> findAvailablePriceReady(@Param("org") UUID organizationId,
                                     @Param("branch") UUID branchId,
                                     @Param("room") UUID roomId,
                                     @Param("ward") UUID wardId,
                                     @Param("at") Instant at,
                                     Pageable pageable);

    @Query("""
            select b from Bed b
            where b.organizationId = :organizationId
              and b.deletedAt is null
              and (:branchId is null or b.branchId = :branchId)
              and (:wardId is null or b.wardId = :wardId)
              and (:roomId is null or b.roomId = :roomId)
              and (b.facilitySetupId is null or exists (
                  select fs.id from FacilitySetupBatch fs
                  where fs.id = b.facilitySetupId and fs.setupStatus = 'SETUP_COMPLETED'))
              and (:status is null or b.status = :status)
            """)
    Page<Bed> searchByOrgAndBranch(@Param("organizationId") UUID organizationId,
                                   @Param("branchId") UUID branchId,
                                   @Param("wardId") UUID wardId,
                                   @Param("roomId") UUID roomId,
                                   @Param("status") String status,
                                   Pageable pageable);

    @Query("""
            select b.status, count(b) from Bed b
            where b.organizationId = :organizationId
              and (:branchId is null or b.branchId = :branchId)
              and (b.facilitySetupId is null or exists (
                  select fs.id from FacilitySetupBatch fs
                  where fs.id = b.facilitySetupId and fs.setupStatus = 'SETUP_COMPLETED'))
            group by b.status
            """)
    java.util.List<Object[]> countStatusForOwner(@Param("organizationId") UUID organizationId,
                                                 @Param("branchId") UUID branchId);
}
