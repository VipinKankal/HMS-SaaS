package com.hms.laboratory;

final class SampleTypeMapper {

    private SampleTypeMapper() { }

    static SampleTypeResponse toResponse(SampleType entity) {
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

    static void apply(SampleType entity, SampleTypeRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setContainerType(request.containerType());
        entity.setStatus(request.status());
    }
}