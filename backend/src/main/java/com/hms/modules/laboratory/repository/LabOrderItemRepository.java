package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabOrderItem;
public interface LabOrderItemRepository extends JpaRepository<LabOrderItem, UUID> {

    List<LabOrderItem> findByLabOrderId(UUID labOrderId);

    long countByLabOrderIdAndStatusNotIn(UUID labOrderId, Collection<String> statuses);

    List<LabOrderItem> findByLabOrderIdAndStatusIn(UUID labOrderId, Collection<String> statuses);

    @org.springframework.data.jpa.repository.Query("""
            select count(i), coalesce(sum(i.priceSnapshot), 0)
            from LabOrderItem i
            join LabOrder o on i.labOrderId = o.id
            where i.labTestMasterId = :testId
              and o.organizationId = :org
              and (:branchId is null or o.branchId = :branchId)
              and (:start is null or o.orderedAt >= :start)
              and (:end is null or o.orderedAt < :end)
            """)
    java.util.List<Object[]> aggregateForOwner(
            @org.springframework.data.repository.query.Param("testId") UUID testId,
            @org.springframework.data.repository.query.Param("org") UUID org,
            @org.springframework.data.repository.query.Param("branchId") UUID branchId,
            @org.springframework.data.repository.query.Param("start") java.time.Instant start,
            @org.springframework.data.repository.query.Param("end") java.time.Instant end);
}