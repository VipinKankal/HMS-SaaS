package com.hms.ipd.mapper;

import com.hms.ipd.dto.request.RoomRequest;
import com.hms.ipd.dto.response.RoomResponse;
import com.hms.ipd.entity.Room;
public final class RoomMapper {

    private RoomMapper() { }

    public static RoomResponse toResponse(Room entity) {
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

    public static void apply(Room entity, RoomRequest request) {
        entity.setWardId(request.wardId());
        entity.setRoomNumber(request.roomNumber());
        entity.setRoomType(request.roomType());
        entity.setStatus(request.status());
    }
}
