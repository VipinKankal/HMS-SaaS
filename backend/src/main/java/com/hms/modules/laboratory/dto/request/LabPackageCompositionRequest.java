package com.hms.modules.laboratory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record LabPackageCompositionRequest(
        @NotNull(message = "included tests are required")
        List<UUID> testIds
) { }

