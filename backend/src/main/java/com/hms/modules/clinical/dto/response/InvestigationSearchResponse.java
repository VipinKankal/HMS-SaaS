package com.hms.modules.clinical.dto.response;

import java.util.List;

public record InvestigationSearchResponse(
        List<InvestigationCatalogItemResponse> items,
        int returnedCount,
        long totalCount,
        boolean hasMore
) { }
