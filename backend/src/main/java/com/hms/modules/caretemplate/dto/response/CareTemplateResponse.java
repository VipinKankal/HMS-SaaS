package com.hms.modules.caretemplate.dto.response;

import com.hms.modules.caretemplate.entity.CareTemplateCategory;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CareTemplateResponse(
        UUID id,
        String templateName,
        CareTemplateCategory category,
        String customCategoryName,
        boolean isFavorite,
        String instructions,
        List<CareTemplateMedicineResponse> medicines,
        Instant createdAt,
        Instant updatedAt) {
}
