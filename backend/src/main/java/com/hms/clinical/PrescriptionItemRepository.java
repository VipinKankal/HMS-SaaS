package com.hms.clinical;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PrescriptionItemRepository extends JpaRepository<PrescriptionItem, UUID> {
}