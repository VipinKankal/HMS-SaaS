package com.hms.radiology;

final class RadiologyProcedureCategoryMapper {

    private RadiologyProcedureCategoryMapper() { }

    static RadiologyProcedureCategoryResponse toResponse(RadiologyProcedureCategory entity) {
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

    static void apply(RadiologyProcedureCategory entity, RadiologyProcedureCategoryRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}