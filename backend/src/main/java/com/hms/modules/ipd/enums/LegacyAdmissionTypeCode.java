package com.hms.modules.ipd.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum LegacyAdmissionTypeCode {
    PLANNED("Planned"),
    DIRECT("Direct");

    private final String displayLabel;

    LegacyAdmissionTypeCode(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public static Optional<LegacyAdmissionTypeCode> fromCode(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(type -> type.name().equals(normalized))
                .findFirst();
    }
}
