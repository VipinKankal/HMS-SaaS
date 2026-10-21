package com.hms.modules.dicom.dto.response;

public record PacsHealthResponse(String status, String detail) {

    public static PacsHealthResponse from(PacsHealth health) {
        return new PacsHealthResponse(health.status(), health.detail());
    }
}
