package com.hms.common.code;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Allocates immutable human-facing codes from PostgreSQL sequences. */
@Service
public class DisplayCodeService {
    private final JdbcTemplate jdbc;

    public DisplayCodeService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String next(String sequence, String prefix) {
        String sql = switch (sequence) {
            case "plan_code_seq", "hospital_code_seq", "branch_code_seq", "addon_code_seq", "subscription_code_seq" ->
                    "select nextval('" + sequence + "')";
            default -> throw new IllegalArgumentException("Unsupported display-code sequence");
        };
        Long value = jdbc.queryForObject(sql, Long.class);
        if (value == null) throw new IllegalStateException("Code sequence returned no value: " + sequence);
        return prefix + String.format("%04d", value);
    }
}
