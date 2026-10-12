package com.hms.ipd;

final class RoomMapper {

    private RoomMapper() { }

    static RoomResponse toResponse(Room entity) {
        return new RoomResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getWardId(),
                entity.getRoomNumber(),
                entity.getRoomType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(Room entity, RoomRequest request) {
        entity.setWardId(request.wardId());
        entity.setRoomNumber(request.roomNumber());
        entity.setRoomType(request.roomType());
        entity.setStatus(request.status());
    }
}
