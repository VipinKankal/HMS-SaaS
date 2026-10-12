package com.hms.laboratory;

final class LabTestMasterMapper {

    private LabTestMasterMapper() { }

    static LabTestMasterResponse toResponse(LabTestMaster entity) {
        return new LabTestMasterResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getSampleTypeId(),
                entity.getPrice(),
                entity.getTurnaroundMinutes(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(LabTestMaster entity, LabTestMasterRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDescription(request.description());
        entity.setSampleTypeId(request.sampleTypeId());
        entity.setPrice(request.price());
        entity.setTurnaroundMinutes(request.turnaroundMinutes());
        entity.setStatus(request.status());
    }
}