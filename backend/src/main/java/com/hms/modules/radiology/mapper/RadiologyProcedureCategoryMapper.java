package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.request.RadiologyProcedureCategoryRequest;
import com.hms.modules.radiology.dto.response.RadiologyProcedureCategoryResponse;
import com.hms.modules.radiology.entity.RadiologyProcedureCategory;
import com.hms.common.catalog.MasterRecordStatus;
public final class RadiologyProcedureCategoryMapper {

    private RadiologyProcedureCategoryMapper() { }

    public static RadiologyProcedureCategoryResponse toResponse(RadiologyProcedureCategory entity) {
        return new RadiologyProcedureCategoryResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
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