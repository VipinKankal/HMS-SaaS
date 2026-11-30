package com.hms.modules.radiology.mapper;

import com.hms.modules.radiology.dto.request.RadiologyModalityRequest;
import com.hms.modules.radiology.dto.response.RadiologyModalityResponse;
import com.hms.modules.radiology.entity.RadiologyModality;
import com.hms.common.catalog.MasterRecordStatus;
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
                entity.getDescription(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(RadiologyModality entity, RadiologyModalityRequest request) {
        entity.setModalityTypeId(request.modalityTypeId());
        entity.setName(request.name());
        if (request.code() != null && !request.code().isBlank()) {
            entity.setCode(request.code().trim());
        }
        entity.setAeTitle(request.aeTitle());
        entity.setLocation(request.location());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}