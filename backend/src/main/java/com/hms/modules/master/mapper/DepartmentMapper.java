package com.hms.modules.master.mapper;

import com.hms.modules.master.dto.request.DepartmentRequest;
import com.hms.modules.master.dto.response.DepartmentResponse;
import com.hms.modules.master.entity.Department;
public final class DepartmentMapper {

    private DepartmentMapper() { }

    public static DepartmentResponse toResponse(Department entity) {
        return new DepartmentResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                0,
                0);
    }

    public static void apply(Department entity, DepartmentRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDescription(request.description());
        entity.setStatus(request.status());
    }
}
