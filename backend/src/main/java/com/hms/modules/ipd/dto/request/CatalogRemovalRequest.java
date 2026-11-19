package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CatalogRemovalRequest(
        @NotBlank @Size(max = 500) String reason
) {
}
