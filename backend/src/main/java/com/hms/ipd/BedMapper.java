package com.hms.ipd;

final class BedMapper {

    private BedMapper() { }

    static BedResponse toResponse(Bed entity) {
        return new BedResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getWardId(),
                entity.getRoomId(),
                entity.getBedNumber(),
                entity.getBedType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Bed entity, BedRequest request) {
        entity.setRoomId(request.roomId());
        entity.setWardId(request.wardId());
        entity.setBedNumber(request.bedNumber());
        entity.setBedType(request.bedType());
        entity.setStatus(request.status());
    }
}
