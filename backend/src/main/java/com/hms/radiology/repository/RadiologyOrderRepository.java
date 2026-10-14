package com.hms.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.radiology.entity.RadiologyOrder;
public interface RadiologyOrderRepository extends JpaRepository<RadiologyOrder, UUID> {

    @Query("""
            select o from RadiologyOrder o
            where (:patientId is null or o.patientId = :patientId)
              and (:procedureId is null or o.procedureId = :procedureId)
              and (:status is null or o.status = :status)
              and o.branchId = :branchId
            """)
    Page<RadiologyOrder> search(@Param("patientId") UUID patientId,
                                @Param("procedureId") UUID procedureId,
                                @Param("status") String status,
                                @Param("branchId") UUID branchId,
                                Pageable pageable);
}