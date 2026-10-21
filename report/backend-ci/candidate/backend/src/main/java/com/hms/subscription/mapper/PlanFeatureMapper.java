package com.hms.subscription.mapper;

import com.hms.subscription.dto.response.PlanFeatureResponse;
import com.hms.subscription.entity.Feature;
import com.hms.subscription.entity.PlanFeature;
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