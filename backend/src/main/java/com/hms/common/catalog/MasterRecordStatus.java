package com.hms.common.catalog;

import java.time.Instant;

public final class MasterRecordStatus {
    private MasterRecordStatus() {
    }

    public static String effective(String status, Instant deletedAt) {
        if (deletedAt != null) {
            return "ARCHIVED";
        }
        return status == null ? "INACTIVE" : status;
    }

    public static String stored(String status) {
        return "ARCHIVED".equals(status) ? "INACTIVE" : status;
    }

    public static boolean matches(String filter, String status, Instant deletedAt) {
        if ("ALL".equals(filter)) {
            return true;
        }
        if ("ARCHIVED".equals(filter)) {
            return deletedAt != null;
        }
        return deletedAt == null && filter.equals(status);
    }
}
