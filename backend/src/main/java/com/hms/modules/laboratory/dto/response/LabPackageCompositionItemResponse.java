package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LabPackageCompositionItemResponse(
        UUID testId,
        String testCodeSnapshot,
        String testNameSnapshot
) { }

