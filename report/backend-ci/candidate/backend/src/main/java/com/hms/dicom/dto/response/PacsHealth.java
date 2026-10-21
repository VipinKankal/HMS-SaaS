package com.hms.modules.dicom.dto.response;

/**
 * Result of a PACS reachability probe.
 */
public record PacsHealth(String status, String detail) {

    public static final String UP = "UP";
    public static final String DOWN = "DOWN";

    public static PacsHealth up(String detail) {
        return new PacsHealth(UP, detail);
    }

    public static PacsHealth down(String detail) {
        return new PacsHealth(DOWN, detail);
    }

    public boolean isUp() {
        return UP.equals(status);
    }
}
