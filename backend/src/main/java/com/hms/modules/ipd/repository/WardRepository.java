package com.hms.modules.ipd.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.ipd.entity.Ward;
public interface WardRepository extends JpaRepository<Ward, UUID> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Ward e where e.id = :id")
    java.util.Optional<Ward> findForUpdate(@Param("id") UUID id);


    Page<Ward> findByBranchId(UUID branchId, Pageable pageable);

    Page<Ward> findByBranchIdAndStatus(UUID branchId, String status, Pageable pageable);

    Page<Ward> findByStatus(String status, Pageable pageable);

    boolean existsByBranchIdAndCodeIgnoreCase(UUID branchId, String code);

    boolean existsByBranchIdAndCodeIgnoreCaseAndIdNot(UUID branchId, String code, UUID id);

    @Query("""
            select w from Ward w
            where w.organizationId = :organizationId
              and (:branchId is null or w.branchId = :branchId)
              and (:status = 'ALL'
                   or (:status = 'ARCHIVED' and w.deletedAt is not null)
                   or (:status <> 'ARCHIVED' and w.deletedAt is null and w.status = :status))
              and (w.facilitySetupId is null
                   or exists (select fs.id from FacilitySetupBatch fs
                              where fs.id = w.facilitySetupId and fs.setupStatus = 'SETUP_COMPLETED')
                   or (:createdBy is not null and w.createdBy = :createdBy))
            """)
    Page<Ward> searchByOrgAndBranch(@Param("organizationId") UUID organizationId,
                                    @Param("branchId") UUID branchId,
                                    @Param("status") String status,
                                    @Param("createdBy") UUID createdBy,
                                    Pageable pageable);
}
