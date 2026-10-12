package com.hms.rbac;

final class PermissionMapper {

    private PermissionMapper() { }

    static PermissionResponse toResponse(Permission entity) {
        return new PermissionResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getModule(),
                entity.getAction(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt());
    }
}
