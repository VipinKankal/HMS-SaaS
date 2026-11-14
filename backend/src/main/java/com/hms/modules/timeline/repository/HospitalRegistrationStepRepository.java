package com.hms.modules.timeline.repository;

import com.hms.modules.timeline.entity.HospitalRegistrationStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalRegistrationStepRepository extends JpaRepository<HospitalRegistrationStep, UUID> {

    List<HospitalRegistrationStep> findByOrganizationIdOrderByStepNumberAsc(UUID organizationId);

    Optional<HospitalRegistrationStep> findByOrganizationIdAndStepNumber(UUID organizationId, Integer stepNumber);

    boolean existsByOrganizationId(UUID organizationId);
}
