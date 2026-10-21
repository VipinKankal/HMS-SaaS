package com.hms.master.mapper;

import com.hms.master.dto.request.BloodGroupMasterRequest;
import com.hms.master.dto.response.BloodGroupMasterResponse;
import com.hms.master.entity.BloodGroupMaster;
public final class BloodGroupMasterMapper {

    private BloodGroupMasterMapper() { }

    public static BloodGroupMasterResponse toResponse(BloodGroupMaster entity) {
        return new BloodGroupMasterResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(BloodGroupMaster entity, BloodGroupMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setStatus(request.status());
    }
}
