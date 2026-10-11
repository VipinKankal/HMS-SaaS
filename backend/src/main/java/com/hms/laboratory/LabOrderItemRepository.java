package com.hms.laboratory;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface LabOrderItemRepository extends JpaRepository<LabOrderItem, UUID> {
}