package com.hms.radiology;

final class RadiologyProcedureMapper {

    private RadiologyProcedureMapper() { }

    static RadiologyProcedureResponse toResponse(RadiologyProcedure entity) {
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

    static void apply(RadiologyProcedure entity, RadiologyProcedureRequest request) {
        entity.setCategoryId(request.categoryId());
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setPrice(request.price());
        entity.setDurationMinutes(request.durationMinutes());
        entity.setStatus(request.status());
    }
}