package com.hms.roles.superadmin.features.mapper;

import com.hms.roles.superadmin.features.dto.FeatureRequest;
import com.hms.roles.superadmin.features.dto.FeatureResponse;
import com.hms.roles.superadmin.features.entity.Feature;
public final class FeatureMapper {

    private FeatureMapper() { }

    public static FeatureResponse toResponse(Feature entity) {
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

    public static void apply(Feature entity, FeatureRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setCategory(request.category());
        entity.setStatus(request.status() == null || request.status().isBlank() ? "ACTIVE" : request.status());
    }
}