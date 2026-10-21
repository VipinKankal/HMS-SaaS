package com.hms.modules.master.mapper;

import com.hms.modules.master.dto.request.GenderMasterRequest;
import com.hms.modules.master.dto.response.GenderMasterResponse;
import com.hms.modules.master.entity.GenderMaster;
public final class GenderMasterMapper {

    private GenderMasterMapper() { }

    public static GenderMasterResponse toResponse(GenderMaster entity) {
        return new GenderMasterResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(GenderMaster entity, GenderMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setStatus(request.status());
    }
}
