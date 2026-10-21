package com.hms.modules.opd.mapper;

import com.hms.modules.opd.dto.request.VisitTypeRequest;
import com.hms.modules.opd.dto.response.VisitTypeResponse;
import com.hms.modules.opd.entity.VisitType;
public final class VisitTypeMapper {

    private VisitTypeMapper() { }

    public static VisitTypeResponse toResponse(VisitType entity) {
        return new VisitTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(VisitType entity, VisitTypeRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}