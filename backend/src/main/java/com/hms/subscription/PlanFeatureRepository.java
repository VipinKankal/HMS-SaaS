package com.hms.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PlanFeatureRepository extends JpaRepository<PlanFeature, UUID> {
}
