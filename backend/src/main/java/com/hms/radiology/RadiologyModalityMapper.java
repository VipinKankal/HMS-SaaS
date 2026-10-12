package com.hms.radiology;

final class RadiologyModalityMapper {

    private RadiologyModalityMapper() { }

    static RadiologyModalityResponse toResponse(RadiologyModality entity) {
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

    static void apply(RadiologyModality entity, RadiologyModalityRequest request) {
        entity.setModalityTypeId(request.modalityTypeId());
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setAeTitle(request.aeTitle());
        entity.setLocation(request.location());
        entity.setStatus(request.status());
    }
}