package com.hms.modules.laboratory.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabSample;
public interface LabSampleRepository extends JpaRepository<LabSample, UUID> {

    List<LabSample> findByLabOrderId(UUID labOrderId);

    Optional<LabSample> findByIdAndLabOrderId(UUID id, UUID labOrderId);

    @Query("""
            select s from LabSample s
            join LabOrder o on o.id = s.labOrderId
            where o.organizationId = :organizationId
              and (:branchId is null or o.branchId = :branchId)
              and (:labOrderId is null or s.labOrderId = :labOrderId)
              and (:status is null or s.status = :status)
            """)
    Page<LabSample> search(@Param("organizationId") UUID organizationId,
                           @Param("branchId") UUID branchId,
                           @Param("labOrderId") UUID labOrderId,
                           @Param("status") String status,
                           Pageable pageable);
}