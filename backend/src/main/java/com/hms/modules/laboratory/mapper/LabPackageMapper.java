package com.hms.modules.laboratory.mapper;

import org.springframework.stereotype.Component;
import com.hms.modules.laboratory.dto.request.LabPackageRequest;
import com.hms.modules.laboratory.dto.response.LabPackageResponse;
import com.hms.modules.laboratory.dto.response.LabPackageCompositionResponse;
import com.hms.modules.laboratory.dto.response.LabPackageCompositionItemResponse;
import com.hms.modules.laboratory.entity.LabPackage;
import com.hms.modules.laboratory.entity.LabPackageCompositionItem;
import com.hms.modules.laboratory.entity.LabPackageCompositionVersion;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class LabPackageMapper {

    public LabPackageResponse toResponse(LabPackage pack) {
        return new LabPackageResponse(
                pack.getId(), pack.getOrganizationId(), pack.getCode(), pack.getName(),
                pack.getDescription(), pack.getCatalogStatus(), pack.getCurrentCompositionVersion(),
                pack.getCreatedBy(), pack.getCreatedAt(), pack.getUpdatedBy(), pack.getUpdatedAt());
    }

    public void apply(LabPackage entity, LabPackageRequest request) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        if (request.catalogStatus() != null && !request.catalogStatus().isBlank()) {
            entity.setCatalogStatus(request.catalogStatus());
        }
    }

    public LabPackageCompositionResponse toCompositionResponse(LabPackageCompositionVersion version,
            List<LabPackageCompositionItem> items) {
        return new LabPackageCompositionResponse(
                version.getId(), version.getPackageId(), version.getVersionNumber(),
                version.getCreatedAt(),
                items.stream().map(this::toItemResponse).collect(Collectors.toList()));
    }

    private LabPackageCompositionItemResponse toItemResponse(LabPackageCompositionItem item) {
        return new LabPackageCompositionItemResponse(item.getTestId(), item.getTestCodeSnapshot(), item.getTestNameSnapshot());
    }
}
