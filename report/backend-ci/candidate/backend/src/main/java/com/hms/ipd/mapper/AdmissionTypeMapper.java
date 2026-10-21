package com.hms.modules.ipd.mapper;

import com.hms.modules.ipd.dto.request.AdmissionTypeRequest;
import com.hms.modules.ipd.dto.response.AdmissionTypeResponse;
import com.hms.modules.ipd.entity.AdmissionType;
public final class AdmissionTypeMapper {

    private AdmissionTypeMapper() { }

    public static AdmissionTypeResponse toResponse(AdmissionType entity) {
        return new AdmissionTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(AdmissionType entity, AdmissionTypeRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setStatus(request.status());
    }
}
