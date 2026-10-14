package com.hms.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.hms.laboratory.entity.LabOrderItem;
public interface LabOrderItemRepository extends JpaRepository<LabOrderItem, UUID> {

    List<LabOrderItem> findByLabOrderId(UUID labOrderId);

    long countByLabOrderIdAndStatusNotIn(UUID labOrderId, Collection<String> statuses);

    List<LabOrderItem> findByLabOrderIdAndStatusIn(UUID labOrderId, Collection<String> statuses);
}