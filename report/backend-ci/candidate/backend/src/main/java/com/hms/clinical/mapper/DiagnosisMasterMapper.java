package com.hms.modules.clinical.mapper;

import com.hms.modules.clinical.dto.request.DiagnosisMasterRequest;
import com.hms.modules.clinical.dto.response.DiagnosisMasterResponse;
import com.hms.modules.clinical.entity.DiagnosisMaster;
public final class DiagnosisMasterMapper {

    private DiagnosisMasterMapper() { }

    public static DiagnosisMasterResponse toResponse(DiagnosisMaster entity) {
        return new DiagnosisMasterResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(DiagnosisMaster entity, DiagnosisMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setStatus(request.status());
    }
}