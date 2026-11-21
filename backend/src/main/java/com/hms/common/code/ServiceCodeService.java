package com.hms.common.code;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Allocates never-reused category codes using PostgreSQL sequences. */
@Service
public class ServiceCodeService {
    private final JdbcTemplate jdbc;

    public ServiceCodeService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String next(String category) {
        String sequence = switch (category) {
            case "LAB" -> "lab_service_code_seq";
            case "RAD" -> "radiology_service_code_seq";
            case "IPD" -> "ipd_package_service_code_seq";
            case "WRD" -> "ward_service_code_seq";
            case "ROM" -> "room_service_code_seq";
            case "BED" -> "bed_service_code_seq";
            case "IPC" -> "ipd_package_category_code_seq";
            case "SVC" -> "service_master_code_seq";
            default -> throw new IllegalArgumentException("Unsupported service category");
        };
        Long number = jdbc.queryForObject("select nextval('" + sequence + "')", Long.class);
        if (number == null) throw new IllegalStateException("Service code sequence returned no value");
        return category + String.format("%03d", number);
    }
}
