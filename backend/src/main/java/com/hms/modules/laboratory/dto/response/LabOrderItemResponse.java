package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LabOrderItemResponse(
        UUID id,
        UUID labOrderId,
        UUID labTestMasterId,
        String testCodeSnapshot,
        String testNameSnapshot,
        java.math.BigDecimal priceSnapshot,
        UUID pricingVersionId,
        String status,
        String priority,
        Instant createdAt,
        Instant updatedAt
) { }
