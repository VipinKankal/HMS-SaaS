package com.hms.modules.clinical.dto.response;

import java.util.UUID;

public record InvestigationCatalogItemResponse(
        UUID id,
        String name,
        String modality,
        String source,
        String code
) { }
