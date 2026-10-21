package com.hms.modules.subscription.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.subscription.entity.Plan;
public interface PlanRepository extends JpaRepository<Plan, UUID> {

    Page<Plan> findByCompanyId(UUID companyId, Pageable pageable);

    Page<Plan> findByCompanyIdAndStatus(UUID companyId, String status, Pageable pageable);

    Page<Plan> findByStatus(String status, Pageable pageable);

    List<Plan> findByStatusOrderByNameAsc(String status);

    Optional<Plan> findByCompanyIdAndCode(UUID companyId, String code);

    Optional<Plan> findByIdAndCompanyId(UUID id, UUID companyId);
}
