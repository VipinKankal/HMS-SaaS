package com.hms.security.rbac.mapper;

import com.hms.security.rbac.dto.request.RoleRequest;
import com.hms.security.rbac.dto.response.RoleResponse;
import com.hms.security.rbac.entity.Role;
public final class RoleMapper {

    private RoleMapper() { }

    public static RoleResponse toResponse(Role entity) {
        return new RoleResponse(
                entity.getId(),
                entity.getCompanyId(),
                entity.getOrganizationId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getScopeType(),
                entity.getSystemRole(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(Role entity, RoleRequest request) {
        entity.setCompanyId(request.companyId());
        entity.setOrganizationId(request.organizationId());
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setScopeType(request.scopeType());
        entity.setStatus(request.status());
    }
}
