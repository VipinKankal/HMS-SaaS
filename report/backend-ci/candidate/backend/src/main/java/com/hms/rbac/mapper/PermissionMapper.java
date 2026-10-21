package com.hms.security.rbac.mapper;

import com.hms.security.rbac.entity.Permission;
import com.hms.security.rbac.PermissionResponse;
public final class PermissionMapper {

    private PermissionMapper() { }

    public static PermissionResponse toResponse(Permission entity) {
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
