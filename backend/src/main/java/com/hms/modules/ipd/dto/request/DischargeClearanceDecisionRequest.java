package com.hms.modules.ipd.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DischargeClearanceDecisionRequest(
        @NotBlank String decision,
        @JsonAlias("reason") @NotBlank @Size(max = 500) String remarks
) { }
