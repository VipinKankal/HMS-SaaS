package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.request.SampleTypeRequest;
import com.hms.modules.laboratory.dto.response.SampleTypeResponse;
import com.hms.modules.laboratory.entity.SampleType;
import com.hms.common.catalog.MasterRecordStatus;
public final class SampleTypeMapper {

    private SampleTypeMapper() { }

    public static SampleTypeResponse toResponse(SampleType entity) {
        return new SampleTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getContainerType(),
                entity.getDescription(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(SampleType entity, SampleTypeRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setContainerType(request.containerType());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}