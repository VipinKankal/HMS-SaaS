package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;

public record LabOrderItemResponse(
        UUID id,
        UUID labOrderId,
        UUID labTestMasterId,
        String testCodeSnapshot,
        String testNameSnapshot,
        @JsonInclude(JsonInclude.Include.NON_NULL) java.math.BigDecimal priceSnapshot,
        @JsonInclude(JsonInclude.Include.NON_NULL) UUID pricingVersionId,
        String status,
        String priority,
        Instant createdAt,
        Instant updatedAt
) { }
