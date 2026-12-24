package com.hms.modules.clinical.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record InvestigationItemRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Pattern(regexp = "LAB|RADIOLOGY") String modality,
        @NotBlank @Pattern(regexp = "IN_HOUSE|EXTERNAL|CUSTOM") String source,
        UUID catalogItemId,
        @Size(max = 2000) String notes,
        boolean catalogRequested
) {
    @JsonIgnore
    @AssertTrue(message = "Catalog item IDs are only allowed for in-house investigations")
    public boolean isCatalogReferenceValid() {
        if (source == null) return true;
        return "IN_HOUSE".equals(source)
                ? catalogItemId != null
                : catalogItemId == null;
    }
}
