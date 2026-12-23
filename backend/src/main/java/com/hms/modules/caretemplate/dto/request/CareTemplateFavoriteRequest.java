package com.hms.modules.caretemplate.dto.request;

import jakarta.validation.constraints.NotNull;

public record CareTemplateFavoriteRequest(@NotNull Boolean isFavorite) {
}
