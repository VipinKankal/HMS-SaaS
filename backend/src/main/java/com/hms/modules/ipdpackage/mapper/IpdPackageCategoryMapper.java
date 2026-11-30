package com.hms.modules.ipdpackage.mapper;

import com.hms.modules.ipdpackage.dto.IpdPackageCategoryRequest;
import com.hms.modules.ipdpackage.dto.IpdPackageCategoryResponse;
import com.hms.modules.ipdpackage.entity.IpdPackageCategory;
import com.hms.common.catalog.MasterRecordStatus;
import java.util.Locale;

public final class IpdPackageCategoryMapper {
    private IpdPackageCategoryMapper() { }

    public static IpdPackageCategoryResponse toResponse(IpdPackageCategory entity) {
        return new IpdPackageCategoryResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                MasterRecordStatus.effective(entity.getStatus(), entity.getDeletedAt()),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(IpdPackageCategory entity, IpdPackageCategoryRequest request) {
        entity.setName(request.name().trim());
        entity.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        if (request.status() != null && !request.status().isBlank()) {
            entity.setStatus(request.status().trim().toUpperCase(Locale.ROOT));
        }
    }
}
