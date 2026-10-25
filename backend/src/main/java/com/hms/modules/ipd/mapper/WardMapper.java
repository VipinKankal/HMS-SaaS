package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.WardRequest;
import com.hms.modules.ipd.dto.response.WardResponse;
import com.hms.modules.ipd.entity.Ward;
public final class WardMapper {

    private WardMapper() { }

    public static WardResponse toResponse(Ward entity) {
        return new WardResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getName(),
                entity.getCode(),
                entity.getWardType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getBuilding(), entity.getFloorNumber(), entity.getGenderPolicy(),
                entity.getDescription(), entity.getInternalNotes(), entity.getCreatedBy(), entity.getVersion());
    }

    public static void apply(Ward entity, WardRequest request) {
        entity.setName(request.name());
        if (entity.getId() == null) entity.setCode(request.code().trim().toUpperCase(java.util.Locale.ROOT));
        entity.setWardType(request.wardType());
        entity.setStatus(request.status());
        entity.setBuilding(request.building().trim());
        entity.setFloorNumber(request.floor());
        entity.setGenderPolicy(request.genderPolicy());
        entity.setDescription(request.description());
        entity.setInternalNotes(request.internalNotes());
    }
}
