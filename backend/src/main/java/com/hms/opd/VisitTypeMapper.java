package com.hms.opd;

final class VisitTypeMapper {

    private VisitTypeMapper() { }

    static VisitTypeResponse toResponse(VisitType entity) {
        return new VisitTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(VisitType entity, VisitTypeRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}