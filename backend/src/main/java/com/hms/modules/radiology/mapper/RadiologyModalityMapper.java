package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
public final class RadiologyModalityMapper {

    private RadiologyModalityMapper() { }

    public static RadiologyModalityResponse toResponse(RadiologyModality entity) {
        return new RadiologyModalityResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getModalityTypeId(),
                entity.getName(),
                entity.getCode(),
                entity.getAeTitle(),
                entity.getLocation(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(RadiologyModality entity, RadiologyModalityRequest request) {
        entity.setModalityTypeId(request.modalityTypeId());
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setAeTitle(request.aeTitle());
        entity.setLocation(request.location());
        entity.setStatus(request.status());
    }
}