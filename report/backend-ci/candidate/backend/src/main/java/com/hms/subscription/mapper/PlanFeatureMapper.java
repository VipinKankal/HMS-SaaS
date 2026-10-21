package com.hms.modules.subscription.mapper;

import com.hms.modules.subscription.dto.response.PlanFeatureResponse;
import com.hms.modules.subscription.entity.Feature;
import com.hms.modules.subscription.entity.PlanFeature;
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