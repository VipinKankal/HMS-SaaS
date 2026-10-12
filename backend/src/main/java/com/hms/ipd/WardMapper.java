package com.hms.ipd;

final class WardMapper {

    private WardMapper() { }

    static WardResponse toResponse(Ward entity) {
        return new WardResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getName(),
                entity.getCode(),
                entity.getWardType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Ward entity, WardRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setWardType(request.wardType());
        entity.setStatus(request.status());
    }
}
