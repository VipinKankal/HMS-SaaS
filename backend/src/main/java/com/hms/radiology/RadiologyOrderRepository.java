package com.hms.radiology;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface RadiologyOrderRepository extends JpaRepository<RadiologyOrder, UUID> {
}