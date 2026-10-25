package com.hms.modules.laboratory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;
import com.hms.modules.laboratory.entity.LabDiscount;

public interface LabDiscountRepository extends JpaRepository<LabDiscount, UUID> {

    Page<LabDiscount> findByOrganizationId(UUID organizationId, Pageable pageable);

    @Query("select d from LabDiscount d where d.organizationId = :org and (:status is null or d.status = :status)"
        + " and (:eligibleType is null or d.eligibleType = :eligibleType)"
        + " order by d.createdAt desc")
    Page<LabDiscount> search(
        @Param("org") UUID organizationId,
        @Param("status") String status,
        @Param("eligibleType") String eligibleType,
        Pageable pageable);
}
