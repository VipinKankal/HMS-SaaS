package com.hms.modules.staff.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.staff.dto.request.StaffProfessionalDetailsRequest;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.UUID;
import com.hms.modules.staff.dto.request.StaffOnboardRequest;
import com.hms.modules.staff.dto.response.StaffOnboardResponse;

/** Stores only profile data. This service never assigns clinical or financial permissions. */
@Service
public class StaffProfessionalDetailsService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final StaffScopeService scope;
    private final AuthorizationService authorization;

    public StaffProfessionalDetailsService(JdbcTemplate jdbc, ObjectMapper mapper,
                                          StaffScopeService scope, AuthorizationService authorization) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.scope = scope;
        this.authorization = authorization;
    }

    public void validate(String role, StaffProfessionalDetailsRequest details) {
        if (details == null) return; // Existing API clients retain their pending/unverified onboarding flow.
        boolean clinical = "DOCTOR".equals(role) || "RADIOLOGY_STAFF".equals(role);
        if (clinical && (blank(details.registrationNumber()) || blank(details.medicalCouncil())
                || blank(details.registrationJurisdiction()))) {
            throw new BusinessValidationException("MEDICAL_REGISTRATION_REQUIRED",
                    "Registration number, medical council and jurisdiction are required");
        }
        if (!blank(details.registrationNumber())
                && !details.registrationNumber().trim().matches("[\\p{L}\\p{N}][\\p{L}\\p{N} /.-]{1,99}")) {
            throw new BusinessValidationException("MEDICAL_REGISTRATION_INVALID", "Invalid registration number");
        }
        if (!blank(details.registrationNumber()) && (blank(details.medicalCouncil()) || blank(details.registrationJurisdiction()))) {
            throw new BusinessValidationException("REGISTRATION_AUTHORITY_REQUIRED", "Registration authority and jurisdiction are required");
        }
    }

    public StaffOnboardResponse replay(UUID organizationId, StaffOnboardRequest request) {
        // One short transaction lock covers duplicate identity and registration races per tenant.
        jdbc.queryForObject("select id from organizations where id = ? for update", UUID.class, organizationId);
        if (request.requestKey() == null) return null;
        return jdbc.query("select created_by, payload_hash, response::text from staff_creation_requests "
                        + "where organization_id = ? and request_key = ?", (rs, row) -> {
                    if (!authorization.currentUserId().equals(rs.getObject(1, UUID.class))
                            || !fingerprint(request).equals(rs.getString(2))) {
                        throw new ConflictException("STAFF_REQUEST_CONFLICT", "This request key is already in use");
                    }
                    try {
                        return mapper.readValue(rs.getString(3), StaffOnboardResponse.class);
                    } catch (JsonProcessingException ex) { throw new IllegalStateException("Unable to read staff result", ex); }
                }, organizationId, request.requestKey()).stream().findFirst().orElse(null);
    }

    public void remember(UUID organizationId, StaffOnboardRequest request, StaffOnboardResponse response) {
        if (request.requestKey() == null) return;
        try {
            jdbc.update("insert into staff_creation_requests(organization_id, request_key, created_by, payload_hash, response) "
                            + "values (?, ?, ?, ?, cast(? as jsonb))", organizationId, request.requestKey(),
                    authorization.currentUserId(), fingerprint(request), mapper.writeValueAsString(response));
        } catch (JsonProcessingException ex) { throw new IllegalStateException("Unable to store staff result", ex); }
    }

    private String fingerprint(StaffOnboardRequest request) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(mapper.writeValueAsBytes(request)));
        } catch (JsonProcessingException | java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Unable to fingerprint staff request", ex);
        }
    }

    @Transactional
    public void save(UUID userId, UUID organizationId, UUID branchId, String role,
                     StaffProfessionalDetailsRequest details) {
        if (details == null) {
            // Legacy clients can create incomplete profiles, but they must still be subject to
            // the clinical credential gate. No new clinical identity bypasses verification.
            if ("DOCTOR".equals(role) || "RADIOLOGY_STAFF".equals(role)) {
                jdbc.update("insert into staff_professional_details(user_id, organization_id, branch_id, role_code, details) "
                        + "values (?, ?, ?, ?, '{}'::jsonb)", userId, organizationId, branchId, role);
            }
            return;
        }
        validate(role, details);
        String registration = trim(details.registrationNumber());
        String authority = registration == null ? null : details.medicalCouncil().trim() + " / " + details.registrationJurisdiction().trim();
        // Serialize concurrent registration checks within the tenant, then rely on the unique index too.
        jdbc.queryForObject("select id from organizations where id = ? for update", UUID.class, organizationId);
        if (registration != null && Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists(select 1 from staff_professional_details where organization_id = ? "
                        + "and lower(registration_authority) = lower(?) and lower(registration_number) = lower(?))",
                Boolean.class, organizationId, authority, registration))) {
            throw new ConflictException("STAFF_REGISTRATION_EXISTS", "Registration is already assigned in this hospital");
        }
        try {
            jdbc.update("insert into staff_professional_details(user_id, organization_id, branch_id, role_code, details, "
                            + "registration_number, registration_authority, credential_status) values (?, ?, ?, ?, cast(? as jsonb), ?, ?, ?)",
                    userId, organizationId, branchId, role, mapper.writeValueAsString(details), registration, authority,
                    ("DOCTOR".equals(role) || "RADIOLOGY_STAFF".equals(role)) ? "UNVERIFIED" : "NOT_APPLICABLE");
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize staff details", ex);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(UUID staffId) {
        authorization.requirePermission("USER_VIEW");
        scope.requireStaff(staffId);
        return jdbc.query("select details::text, credential_status from staff_professional_details where user_id = ?",
                (rs, row) -> {
                    try {
                        return Map.<String, Object>of("details", mapper.readValue(rs.getString(1), Map.class), "credentialStatus", rs.getString(2));
                    } catch (JsonProcessingException ex) {
                        throw new IllegalStateException("Unable to read staff details", ex);
                    }
                }, staffId).stream().findFirst().orElse(Map.of());
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    Map<String, String> summary(UUID staffId) {
        return jdbc.query("select coalesce((select i.status from staff_invitations i where i.user_id = u.id "
                        + "order by i.created_at desc limit 1), 'NOT_ISSUED'), coalesce(p.credential_status, 'NOT_RECORDED'), "
                        + "coalesce(p.details->>'joiningDate', ''), coalesce((select string_agg(d.name, ', ' order by d.name) "
                        + "from user_departments ud join departments d on d.id = ud.department_id "
                        + "where ud.user_id = u.id and ud.status = 'ACTIVE'), '') "
                        + "from users u left join staff_professional_details p on p.user_id = u.id where u.id = ?",
                (rs, row) -> Map.of("invitationStatus", rs.getString(1), "credentialStatus", rs.getString(2),
                        "joiningDate", rs.getString(3), "departmentNames", rs.getString(4)), staffId)
                .stream().findFirst().orElse(Map.of());
    }
    private static String trim(String value) { return blank(value) ? null : value.trim(); }
}
