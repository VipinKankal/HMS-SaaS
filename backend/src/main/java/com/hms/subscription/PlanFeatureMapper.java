package com.hms.subscription;

final class PlanFeatureMapper {

    private PlanFeatureMapper() { }

    static PlanFeatureResponse toResponse(PlanFeature entity) {
        Feature feature = entity.getFeature();
        return new PlanFeatureResponse(
                feature == null ? null : feature.getId(),
                feature == null ? null : feature.getCode(),
                feature == null ? null : feature.getName(),
                entity.getEnabled(),
                entity.getLimitsJson());
    }
}