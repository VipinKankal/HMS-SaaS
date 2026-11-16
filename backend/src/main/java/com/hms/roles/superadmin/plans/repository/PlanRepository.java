package com.hms.roles.superadmin.plans.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.roles.superadmin.plans.entity.Plan;
public interface PlanRepository extends JpaRepository<Plan, UUID> {

    Page<Plan> findByStatus(String status, Pageable pageable);

    List<Plan> findByStatusOrderByNameAsc(String status);

    Optional<Plan> findByCode(String code);
    Optional<Plan> findFirstByNameIgnoreCase(String name);

    Optional<Plan> findById(UUID id);
}
