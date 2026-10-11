package com.hms.master;

final class GenderMasterMapper {

    private GenderMasterMapper() { }

    static GenderMasterResponse toResponse(GenderMaster entity) {
        return new GenderMasterResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(GenderMaster entity, GenderMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setStatus(request.status());
    }
}
