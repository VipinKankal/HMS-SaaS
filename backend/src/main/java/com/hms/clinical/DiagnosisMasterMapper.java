package com.hms.clinical;

final class DiagnosisMasterMapper {

    private DiagnosisMasterMapper() { }

    static DiagnosisMasterResponse toResponse(DiagnosisMaster entity) {
        return new DiagnosisMasterResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(DiagnosisMaster entity, DiagnosisMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setStatus(request.status());
    }
}