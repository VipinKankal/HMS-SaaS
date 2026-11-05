package com.hms.roles.superadmin.plans.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.roles.superadmin.plans.entity.Plan;
public interface PlanRepository extends JpaRepository<Plan, UUID> {

    Page<Plan> findByCompanyId(UUID companyId, Pageable pageable);

    Page<Plan> findByCompanyIdAndStatus(UUID companyId, String status, Pageable pageable);

    Page<Plan> findByCompanyIdAndStatusAndBranchIdIsNull(UUID companyId, String status, Pageable pageable);

    @Query("select p from Plan p where p.company.id = :companyId and p.status = :status "
            + "and (p.branchId is null or p.branchId = :branchId)")
    Page<Plan> findAvailableForBranch(@Param("companyId") UUID companyId, @Param("branchId") UUID branchId,
                                      @Param("status") String status, Pageable pageable);

    Page<Plan> findByStatus(String status, Pageable pageable);

    List<Plan> findByStatusOrderByNameAsc(String status);

    Optional<Plan> findByCompanyIdAndCode(UUID companyId, String code);
    Optional<Plan> findFirstByCompanyIdAndNameIgnoreCase(UUID companyId, String name);

    Optional<Plan> findByIdAndCompanyId(UUID id, UUID companyId);
}
