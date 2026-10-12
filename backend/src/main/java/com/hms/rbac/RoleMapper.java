package com.hms.rbac;

final class RoleMapper {

    private RoleMapper() { }

    static RoleResponse toResponse(Role entity) {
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

    static void apply(Role entity, RoleRequest request) {
        entity.setCompanyId(request.companyId());
        entity.setOrganizationId(request.organizationId());
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setScopeType(request.scopeType());
        entity.setStatus(request.status());
    }
}
