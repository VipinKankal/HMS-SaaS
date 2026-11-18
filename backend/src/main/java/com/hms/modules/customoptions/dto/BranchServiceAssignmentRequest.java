package com.hms.modules.customoptions.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record BranchServiceAssignmentRequest(@NotNull UUID serviceId, @NotEmpty List<@NotNull UUID> targetBranchIds,
                                             String availabilityStatus) { }
