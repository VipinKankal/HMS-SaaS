package com.hms.modules.laboratory.mapper;

import com.hms.modules.laboratory.dto.response.LabResultValueResponse;
import com.hms.modules.laboratory.entity.LabResultValue;
public final class LabResultValueMapper {

    private LabResultValueMapper() { }

    public static LabResultValueResponse toResponse(LabResultValue entity) {
        return new LabResultValueResponse(
                entity.getId(),
                entity.getLabResultId(),
                entity.getParameterName(),
                entity.getValueText(),
                entity.getUnit(),
                entity.getReferenceRange(),
                entity.getAbnormalFlag(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}