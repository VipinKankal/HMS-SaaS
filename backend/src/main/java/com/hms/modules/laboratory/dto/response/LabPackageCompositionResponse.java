package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LabPackageCompositionResponse(
        UUID compositionVersionId,
        UUID packageId,
        Integer versionNumber,
        Instant createdAt,
        List<LabPackageCompositionItemResponse> items
) { }

