package com.hms.radiology.mapper;

import com.hms.radiology.dto.request.RadiologyProcedureRequest;
import com.hms.radiology.dto.response.RadiologyProcedureResponse;
import com.hms.radiology.entity.RadiologyProcedure;
public final class RadiologyProcedureMapper {

    private RadiologyProcedureMapper() { }

    public static RadiologyProcedureResponse toResponse(RadiologyProcedure entity) {
        return new RadiologyProcedureResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getCategoryId(),
                entity.getName(),
                entity.getCode(),
                entity.getPrice(),
                entity.getDurationMinutes(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(RadiologyProcedure entity, RadiologyProcedureRequest request) {
        entity.setCategoryId(request.categoryId());
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setPrice(request.price());
        entity.setDurationMinutes(request.durationMinutes());
        entity.setStatus(request.status());
    }
}