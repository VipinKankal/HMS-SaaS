package com.hms.modules.customoptions.service;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.customoptions.dto.BranchCustomOptionRequest;
import com.hms.modules.customoptions.dto.BranchCustomOptionResponse;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BranchCustomOptionService {
    private final JdbcTemplate jdbc;
    private final AuthorizationService authorization;

    public BranchCustomOptionService(JdbcTemplate jdbc, AuthorizationService authorization) {
        this.jdbc = jdbc;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public List<BranchCustomOptionResponse> list(String fieldKey) {
        authorization.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        StringBuilder sql = new StringBuilder("select id, branch_id, field_key, option_value, status, created_at, updated_at "
                + "from branch_custom_options where organization_id=? and branch_id=? ");
        List<Object> args = new ArrayList<>(List.of(organizationId, branchId));
        if (fieldKey != null && !fieldKey.isBlank()) {
            sql.append("and field_key=? ");
            args.add(fieldKey.trim());
        }
        sql.append("order by field_key, normalized_value");
        return jdbc.query(sql.toString(), (rs, row) -> response(rs), args.toArray());
    }

    @Transactional
    public BranchCustomOptionResponse create(BranchCustomOptionRequest request) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID id = UUID.randomUUID();
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        String fieldKey = request.fieldKey().trim();
        String value = request.optionValue().trim();
        String normalized = value.toLowerCase(Locale.ROOT);
        try {
            jdbc.update("insert into branch_custom_options "
                    + "(id,organization_id,branch_id,field_key,option_value,normalized_value,created_by) "
                    + "values(?,?,?,?,?,?,?)", id, organizationId, branchId, fieldKey, value, normalized,
                    authorization.currentUserId());
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw new ConflictException("BRANCH_CUSTOM_OPTION_EXISTS", "This custom value already exists for the branch");
        }
        return get(id);
    }

    @Transactional
    public BranchCustomOptionResponse updateStatus(UUID id, String status) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw new IllegalArgumentException("Status must be ACTIVE or INACTIVE");
        }
        int updated = jdbc.update("update branch_custom_options set status=?, updated_at=now() "
                + "where id=? and organization_id=? and branch_id=?", normalized, id,
                authorization.requireOrganizationId(), authorization.requireBranchId());
        if (updated == 0) throw new ResourceNotFoundException("BRANCH_CUSTOM_OPTION_NOT_FOUND", "Custom option not found");
        return get(id);
    }

    private BranchCustomOptionResponse get(UUID id) {
        return jdbc.query("select id, branch_id, field_key, option_value, status, created_at, updated_at "
                        + "from branch_custom_options where id=? and organization_id=? and branch_id=?",
                (rs, row) -> response(rs), id, authorization.requireOrganizationId(), authorization.requireBranchId())
                .stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_CUSTOM_OPTION_NOT_FOUND", "Custom option not found"));
    }

    private static BranchCustomOptionResponse response(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new BranchCustomOptionResponse(rs.getObject("id", UUID.class), rs.getObject("branch_id", UUID.class),
                rs.getString("field_key"), rs.getString("option_value"), rs.getString("status"),
                rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant());
    }
}
