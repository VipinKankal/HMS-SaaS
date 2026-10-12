package com.hms.dicom;

public record PacsHealthResponse(String status, String detail) {

    public static PacsHealthResponse from(PacsHealth health) {
        return new PacsHealthResponse(health.status(), health.detail());
    }
}
