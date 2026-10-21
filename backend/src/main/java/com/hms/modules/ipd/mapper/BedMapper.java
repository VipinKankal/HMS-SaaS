package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.ipd.entity.Bed;
public final class BedMapper {

    private BedMapper() { }

    public static BedResponse toResponse(Bed entity) {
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

    public static void apply(Bed entity, BedRequest request) {
        entity.setRoomId(request.roomId());
        entity.setWardId(request.wardId());
        entity.setBedNumber(request.bedNumber());
        entity.setBedType(request.bedType());
        entity.setStatus(request.status());
    }
}
