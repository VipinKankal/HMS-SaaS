package com.hms.modules.ipd.repository;

import com.hms.modules.ipd.entity.FacilitySetupBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface FacilitySetupBatchRepository extends JpaRepository<FacilitySetupBatch, UUID> { }
