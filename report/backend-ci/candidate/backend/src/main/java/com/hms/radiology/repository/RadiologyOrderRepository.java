package com.hms.modules.radiology.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.radiology.entity.RadiologyOrder;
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

    @Query("""
            select count(o) from RadiologyOrder o
            where o.procedureId = :procedureId
              and o.organizationId = :org
              and (:branchId is null or o.branchId = :branchId)
              and (:start is null or o.orderedAt >= :start)
              and (:end is null or o.orderedAt < :end)
            """)
    long countForOwner(@Param("procedureId") UUID procedureId,
                       @Param("org") UUID org,
                       @Param("branchId") UUID branchId,
                       @Param("start") java.time.Instant start,
                       @Param("end") java.time.Instant end);
}