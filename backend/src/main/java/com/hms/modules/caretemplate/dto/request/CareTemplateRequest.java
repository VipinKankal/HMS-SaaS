package com.hms.modules.caretemplate.dto.request;

import com.hms.modules.caretemplate.entity.CareTemplateCategory;
import com.hms.modules.caretemplate.validation.ValidCareTemplateCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@ValidCareTemplateCategory
public record CareTemplateRequest(
        @NotBlank @Size(max = 120) String templateName,
        @NotNull CareTemplateCategory category,
        /** Ignored and normalized to null unless category is OTHER. */
        @Size(max = 60) String customCategoryName,
        @NotBlank @Size(max = 4000) String instructions,
        List<@Valid CareTemplateMedicineRequest> medicines) {
    public CareTemplateRequest {
        medicines = medicines == null ? List.of() : List.copyOf(medicines);
    }
}
