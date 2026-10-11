package com.hms.radiology;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface RadiologyProcedureCategoryRepository extends JpaRepository<RadiologyProcedureCategory, UUID> {
}