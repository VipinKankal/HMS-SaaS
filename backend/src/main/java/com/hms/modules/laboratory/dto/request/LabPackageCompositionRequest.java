package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record LabPackageCompositionRequest(
        @NotNull(message = "included tests are required")
        List<UUID> testIds
) { }

