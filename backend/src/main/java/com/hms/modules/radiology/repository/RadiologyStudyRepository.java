package com.hms.modules.radiology.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyStudy;
public interface RadiologyStudyRepository extends JpaRepository<RadiologyStudy, UUID> {

    List<RadiologyStudy> findByRadiologyOrderId(UUID radiologyOrderId);

    @Query("""
            select s from RadiologyStudy s
            join RadiologyOrder o on s.radiologyOrderId = o.id
            where (:orderId is null or s.radiologyOrderId = :orderId)
              and (:status is null or s.status = :status)
              and o.branchId = :branchId
            """)
    Page<RadiologyStudy> search(@Param("orderId") UUID orderId,
                                @Param("status") String status,
                                @Param("branchId") UUID branchId,
                                Pageable pageable);
}