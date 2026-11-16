package com.hms.modules.laboratory.dto.response;

import java.util.UUID;

public record LabPackageCompositionItemResponse(
        UUID testId,
        String testCodeSnapshot,
        String testNameSnapshot
) { }

