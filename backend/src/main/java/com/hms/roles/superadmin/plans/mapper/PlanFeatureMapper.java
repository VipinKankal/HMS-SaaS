package com.hms.roles.superadmin.plans.mapper;

import com.hms.roles.superadmin.plans.dto.PlanFeatureResponse;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
public final class PlanFeatureMapper {

    private PlanFeatureMapper() { }

    public static PlanFeatureResponse toResponse(PlanFeature entity) {
        Feature feature = entity.getFeature();
        return new PlanFeatureResponse(
                feature == null ? null : feature.getId(),
                feature == null ? null : feature.getCode(),
                feature == null ? null : feature.getName(),
                entity.getEnabled(),
                entity.getLimitsJson());
    }
}