package com.hms.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlanFeatureRepository extends JpaRepository<PlanFeature, UUID> {

    List<PlanFeature> findByPlanId(UUID planId);

    List<PlanFeature> findByPlanIdAndEnabledTrue(UUID planId);

    Optional<PlanFeature> findByPlanIdAndFeatureId(UUID planId, UUID featureId);

    void deleteByPlanId(UUID planId);
}
