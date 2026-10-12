package com.hms.ipd;

final class AdmissionTypeMapper {

    private AdmissionTypeMapper() { }

    static AdmissionTypeResponse toResponse(AdmissionType entity) {
        return new AdmissionTypeResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(AdmissionType entity, AdmissionTypeRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setStatus(request.status());
    }
}
