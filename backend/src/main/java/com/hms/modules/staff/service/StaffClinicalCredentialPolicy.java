package com.hms.modules.staff.service;

import com.hms.common.exception.AuthorizationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.UUID;

/** Additional gate for professionals enrolled through the new wizard; RBAC remains mandatory. */
@Service
public class StaffClinicalCredentialPolicy {
    private final JdbcTemplate jdbc;
    public StaffClinicalCredentialPolicy(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void requireVerified(UUID userId) {
        refresh(userId);
        Boolean restricted = jdbc.queryForObject("select exists(select 1 from staff_professional_details "
                        + "where user_id = ? and role_code in ('DOCTOR', 'RADIOLOGY_STAFF') and credential_status <> 'VERIFIED')",
                Boolean.class, userId);
        if (Boolean.TRUE.equals(restricted)) {
            throw new AuthorizationException("PROFESSIONAL_CREDENTIALS_UNVERIFIED", "Verified professional credentials are required for clinical sign-off");
        }
    }

    public void refresh(UUID userId) {
        jdbc.update("update staff_professional_details p set credential_status = case when p.registration_number is not null and "
                + "exists(select 1 from staff_document_metadata d where d.user_id = p.user_id "
                + "and d.category = 'PROFESSIONAL_LICENSE' and d.verification_status = 'VERIFIED' "
                + "and (d.expires_at is null or d.expires_at > now())) and "
                + "exists(select 1 from staff_document_metadata d where d.user_id = p.user_id "
                + "and d.category = 'QUALIFICATION' and d.verification_status = 'VERIFIED' "
                + "and (d.expires_at is null or d.expires_at > now())) "
                + "then 'VERIFIED' else 'UNVERIFIED' end "
                + "where p.user_id = ? and p.role_code in ('DOCTOR', 'RADIOLOGY_STAFF')", userId);
    }
}
