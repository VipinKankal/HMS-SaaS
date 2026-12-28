package com.hms.modules.patient.dto.response;

import java.util.List;

import com.hms.common.response.PageResponse;

public record PatientDirectoryResponse(
        List<PatientResponse> content,
        int page,
        int size,
        long filteredTotalElements,
        int totalPages,
        long totalCount,
        long standardCount,
        long emergencyCount) {
    public PatientDirectoryResponse {
        content = content == null ? List.of() : List.copyOf(content);
    }

    public static PatientDirectoryResponse from(PageResponse<PatientResponse> page,
            long totalCount, long standardCount, long emergencyCount) {
        return new PatientDirectoryResponse(page.content(), page.page(), page.size(), page.totalElements(),
                page.totalPages(), totalCount, standardCount, emergencyCount);
    }
}
