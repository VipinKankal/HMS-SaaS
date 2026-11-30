package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.response.RoomResponse;
import com.hms.modules.ipd.entity.Room;
import com.hms.common.catalog.MasterRecordStatus;
public final class RoomMapper {

    private RoomMapper() { }

    public static RoomResponse toResponse(Room entity) {
        return new RoomResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getWardId(),
                entity.getRoomNumber(),
                entity.getServiceCode(),
                entity.getRoomType(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getRoomName(),
                entity.getLocation(),
                entity.getCapacity(),
                entity.getEligibility(),
                entity.getFacilities(),
                entity.getNotes(),
                entity.getUpdatedAt(), 0, 0, 0, 0, 0);
    }

    public static void apply(Room entity, RoomRequest request) {
        entity.setWardId(request.wardId());
        entity.setRoomNumber(request.roomNumber());
        entity.setRoomType(request.roomType());
        entity.setStatus(request.status());
        entity.setRoomName(request.roomName());
        entity.setLocation(request.location());
        entity.setCapacity(request.capacity());
        entity.setEligibility(request.eligibility());
        entity.setFacilities(request.facilities());
        entity.setNotes(request.notes());

    }
}
