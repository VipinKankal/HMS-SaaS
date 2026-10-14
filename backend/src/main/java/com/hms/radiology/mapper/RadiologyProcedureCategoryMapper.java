package com.hms.radiology.mapper;

import com.hms.radiology.dto.request.RadiologyProcedureCategoryRequest;
import com.hms.radiology.dto.response.RadiologyProcedureCategoryResponse;
import com.hms.radiology.entity.RadiologyProcedureCategory;
public final class RadiologyProcedureCategoryMapper {

    private RadiologyProcedureCategoryMapper() { }

    public static RadiologyProcedureCategoryResponse toResponse(RadiologyProcedureCategory entity) {
        return new RadiologyProcedureCategoryResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(RadiologyProcedureCategory entity, RadiologyProcedureCategoryRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}