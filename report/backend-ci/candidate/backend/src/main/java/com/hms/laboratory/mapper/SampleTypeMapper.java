package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.request.SampleTypeRequest;
import com.hms.modules.laboratory.dto.response.SampleTypeResponse;
import com.hms.modules.laboratory.entity.SampleType;
public final class SampleTypeMapper {

    private SampleTypeMapper() { }

    public static SampleTypeResponse toResponse(SampleType entity) {
        return new SampleTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getContainerType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(SampleType entity, SampleTypeRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setContainerType(request.containerType());
        entity.setStatus(request.status());
    }
}