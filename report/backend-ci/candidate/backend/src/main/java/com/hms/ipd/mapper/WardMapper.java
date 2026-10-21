package com.hms.ipd.mapper;

import com.hms.ipd.dto.request.WardRequest;
import com.hms.ipd.dto.response.WardResponse;
import com.hms.ipd.entity.Ward;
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
                entity.getUpdatedAt());
    }

    public static void apply(Ward entity, WardRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setWardType(request.wardType());
        entity.setStatus(request.status());
    }
}
