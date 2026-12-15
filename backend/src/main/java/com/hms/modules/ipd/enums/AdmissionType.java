package com.hms.modules.ipd.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum AdmissionType {
    EMERGENCY("Emergency"),
    ELECTIVE("Elective"),
    MEDICAL("Medical"),
    SURGICAL("Surgical"),
    MATERNITY("Maternity"),
    DAY_CARE("Day Care"),
    OBSERVATION("Observation"),
    TRANSFER("Inter-hospital Transfer");

    private final String displayLabel;

    AdmissionType(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public static Optional<AdmissionType> fromCode(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(type -> type.name().equals(normalized))
                .findFirst();
    }
}
