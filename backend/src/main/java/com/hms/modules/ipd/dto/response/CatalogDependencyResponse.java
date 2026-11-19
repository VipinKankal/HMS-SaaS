package com.hms.modules.ipd.dto.response;

import java.util.List;
import java.util.UUID;

public record CatalogDependencyResponse(
        String recordType,
        UUID recordId,
        String code,
        String name,
        String configurationStatus,
        String occupancyStatus,
        boolean canDeactivate,
        boolean canRemove,
        List<DependencyCheckResponse> statusChecks,
        List<DependencyCheckResponse> removalChecks
) {
}
