package com.hms.modules.laboratory.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.laboratory.entity.LabResult;
public interface LabResultRepository extends JpaRepository<LabResult, UUID> {

    Optional<LabResult> findFirstByLabOrderItemIdOrderByCreatedAtDesc(UUID labOrderItemId);

    List<LabResult> findByLabOrderItemIdIn(Collection<UUID> labOrderItemIds);
}