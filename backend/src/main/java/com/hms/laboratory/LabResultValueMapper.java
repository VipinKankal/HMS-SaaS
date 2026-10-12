package com.hms.laboratory;

final class LabResultValueMapper {

    private LabResultValueMapper() { }

    static LabResultValueResponse toResponse(LabResultValue entity) {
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