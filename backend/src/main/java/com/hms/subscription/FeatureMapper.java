package com.hms.subscription;

final class FeatureMapper {

    private FeatureMapper() { }

    static FeatureResponse toResponse(Feature entity) {
        return new FeatureResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getCategory(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Feature entity, FeatureRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setCategory(request.category());
        entity.setStatus(request.status() == null || request.status().isBlank() ? "ACTIVE" : request.status());
    }
}