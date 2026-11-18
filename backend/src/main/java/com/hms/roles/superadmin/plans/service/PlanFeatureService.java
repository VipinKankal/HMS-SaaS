package com.hms.roles.superadmin.plans.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.roles.superadmin.plans.dto.PlanFeatureResponse;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.roles.superadmin.plans.dto.PlanFeatureEntry;
import com.hms.roles.superadmin.plans.mapper.PlanFeatureMapper;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
@Service
public class PlanFeatureService {

    private static final String PLAN_NOT_FOUND_CODE = "PLAN_NOT_FOUND";
    private static final String FEATURE_NOT_FOUND_CODE = "FEATURE_NOT_FOUND";
    private static final String FEATURE_REFERENCE_REQUIRED_CODE = "FEATURE_REFERENCE_REQUIRED";

    private final PlanRepository planRepository;
    private final PlanFeatureRepository planFeatureRepository;
    private final FeatureRepository featureRepository;
    private final com.hms.security.PlatformAccessService access;

    public PlanFeatureService(PlanRepository planRepository,
                              PlanFeatureRepository planFeatureRepository,
                              FeatureRepository featureRepository, com.hms.security.PlatformAccessService access) {
        this.planRepository = planRepository;
        this.planFeatureRepository = planFeatureRepository;
        this.featureRepository = featureRepository;
        this.access=access;
    }

    @Transactional(readOnly = true)
    public List<PlanFeatureResponse> list(UUID planId) {
        requirePlan(planId);
        return planFeatureRepository.findByPlanId(planId).stream()
                .map(PlanFeatureMapper::toResponse)
                .toList();
    }

    @Transactional
    public List<PlanFeatureResponse> replace(UUID planId, List<PlanFeatureEntry> entries) {
        Plan plan = requirePlan(planId);
        Map<UUID, PlanFeature> existing = new HashMap<>();
        for (PlanFeature planFeature : planFeatureRepository.findByPlanId(planId)) {
            existing.put(planFeature.getFeature().getId(), planFeature);
        }
        Set<UUID> selectedFeatureIds = new HashSet<>();
        List<PlanFeature> planFeatures = new ArrayList<>(entries == null ? 0 : entries.size());
        for (PlanFeatureEntry entry : entries == null ? List.<PlanFeatureEntry>of() : entries) {
            if (entry.enabled() == null) {
                throw new BusinessValidationException("FEATURE_ENABLED_REQUIRED",
                        "Each plan feature entry must specify enabled");
            }
            Feature feature = resolveFeature(entry);
            if (!selectedFeatureIds.add(feature.getId())) {
                throw new BusinessValidationException("PLAN_FEATURE_DUPLICATE",
                        "A feature can only be specified once per plan");
            }
            PlanFeature planFeature = existing.remove(feature.getId());
            if (planFeature == null) {
                planFeature = new PlanFeature();
                planFeature.setPlan(plan);
                planFeature.setFeature(feature);
            }
            planFeature.setEnabled(entry.enabled());
            planFeature.setLimitsJson(entry.limitsJson());
            planFeatures.add(planFeature);
        }
        if (!existing.isEmpty()) planFeatureRepository.deleteAll(existing.values());
        planFeatureRepository.saveAll(planFeatures);
        return planFeatures.stream().map(PlanFeatureMapper::toResponse).toList();
    }

    private Feature resolveFeature(PlanFeatureEntry entry) {
        if (entry.featureId() != null) {
            return featureRepository.findById(entry.featureId())
                    .orElseThrow(() -> new BusinessValidationException(FEATURE_NOT_FOUND_CODE,
                            "Unknown feature id: " + entry.featureId()));
        }
        if (entry.featureCode() != null && !entry.featureCode().isBlank()) {
            return featureRepository.findByCode(entry.featureCode())
                    .orElseThrow(() -> new BusinessValidationException(FEATURE_NOT_FOUND_CODE,
                            "Unknown feature code: " + entry.featureCode()));
        }
        throw new BusinessValidationException(FEATURE_REFERENCE_REQUIRED_CODE,
                "Each plan feature entry must specify featureId or featureCode");
    }

    private Plan requirePlan(UUID planId) {
        access.requireAdministrator();
        Plan plan = planRepository.findById(planId).orElseThrow(() ->
                new ResourceNotFoundException(PLAN_NOT_FOUND_CODE, "Plan not found"));
        return plan;
    }
}
