package com.hms.opd;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface VisitTypeRepository extends JpaRepository<VisitType, UUID> {
}