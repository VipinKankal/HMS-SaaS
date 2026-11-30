package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.WardRequest;
import com.hms.modules.ipd.dto.response.WardResponse;
import com.hms.modules.ipd.entity.Ward;
import com.hms.common.catalog.MasterRecordStatus;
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
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getBuilding(), entity.getFloorNumber(), entity.getGenderPolicy(),
                entity.getDescription(), entity.getInternalNotes(), entity.getCreatedBy(), entity.getVersion());
    }

    public static void apply(Ward entity, WardRequest request) {
        entity.setName(request.name());
        entity.setWardType(request.wardType());
        entity.setStatus(request.status());
        entity.setBuilding(request.building().trim());
        entity.setFloorNumber(request.floor());
        entity.setGenderPolicy(request.genderPolicy());
        entity.setDescription(request.description());
        entity.setInternalNotes(request.internalNotes());
    }
}
