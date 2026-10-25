package com.hms.modules.laboratory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.UUID;
import com.hms.modules.laboratory.entity.LabTaxRule;

public interface LabTaxRuleRepository extends JpaRepository<LabTaxRule, UUID> {

    Page<LabTaxRule> findByOrganizationId(UUID organizationId, Pageable pageable);

    @Query("select t from LabTaxRule t where t.organizationId = :org and (:status is null or t.status = :status)"
        + " order by t.createdAt desc")
    Page<LabTaxRule> search(
        @Param("org") UUID organizationId,
        @Param("status") String status,
        Pageable pageable);
}
