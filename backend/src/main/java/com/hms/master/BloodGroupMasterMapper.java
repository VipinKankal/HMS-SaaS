package com.hms.master;

final class BloodGroupMasterMapper {

    private BloodGroupMasterMapper() { }

    static BloodGroupMasterResponse toResponse(BloodGroupMaster entity) {
        return new BloodGroupMasterResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void apply(BloodGroupMaster entity, BloodGroupMasterRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setStatus(request.status());
    }
}
