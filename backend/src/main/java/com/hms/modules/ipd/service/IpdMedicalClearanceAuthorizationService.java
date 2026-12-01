package com.hms.modules.ipd.service;

import com.hms.common.exception.AuthorizationException;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.dto.response.DoctorCandidateResponse;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class IpdMedicalClearanceAuthorizationService {

    private static final String APPROVAL_PERMISSION = "IPD_MEDICAL_CLEARANCE_APPROVE";

    private final AuthorizationService authorizationService;
    private final JdbcTemplate jdbc;

    public IpdMedicalClearanceAuthorizationService(
            AuthorizationService authorizationService, JdbcTemplate jdbc) {
        this.authorizationService = authorizationService;
        this.jdbc = jdbc;
    }

    public DoctorActor requireActiveDoctor() {
        AuthenticatedUser user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN") || user.hasRole("HOSPITAL_ADMIN")
                || user.hasRole("HOSPITAL_OWNER") || user.hasRole("RECEPTIONIST")
                || !user.hasRole("DOCTOR")) {
            throw denied();
        }
        authorizationService.requirePermission(APPROVAL_PERMISSION);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        List<DoctorActor> actors = jdbc.query("""
                select dp.id
                from users u
                join doctor_profiles dp on dp.user_id = u.id and dp.status = 'ACTIVE'
                join user_branches ub on ub.user_id = u.id
                    and ub.organization_id = ? and ub.branch_id = ? and ub.status = 'ACTIVE'
                join branches b on b.id = ub.branch_id
                    and b.organization_id = ub.organization_id and b.status = 'ACTIVE'
                join user_roles ur on ur.user_id = u.id
                    and ur.organization_id = u.organization_id and ur.status = 'ACTIVE'
                    and (ur.branch_id is null or ur.branch_id = ub.branch_id)
                join roles r on r.id = ur.role_id and r.code = 'DOCTOR' and r.status = 'ACTIVE'
                where u.id = ? and u.organization_id = ?
                  and u.status = 'ACTIVE' and u.account_status = 'ACTIVE'
                """, (rs, row) -> new DoctorActor(
                user.userId(), rs.getObject("id", UUID.class), organizationId, branchId,
                null, null), organizationId, branchId, user.userId(), organizationId);
        if (actors.isEmpty()) {
            throw denied();
        }
        return actors.getFirst();
    }

    public DoctorActor requireAuthorizedDoctor(Admission admission) {
        DoctorActor actor = requireActiveDoctor();
        requireAdmissionScope(admission, actor);
        if (isTreatingDoctor(admission.getId(), actor.doctorProfileId())) {
            return actor.withAuthorization("TREATING_DOCTOR", null);
        }
        List<UUID> authorizations = jdbc.query("""
                select id
                from ipd_covering_doctor_authorizations
                where organization_id = ? and branch_id = ? and admission_id = ?
                  and doctor_profile_id = ? and revoked_at is null
                  and valid_from <= NOW() and valid_until > NOW()
                order by authorized_at desc, id
                limit 1
                """, (rs, row) -> rs.getObject("id", UUID.class),
                actor.organizationId(), actor.branchId(), admission.getId(), actor.doctorProfileId());
        if (authorizations.isEmpty()) {
            throw denied();
        }
        return actor.withAuthorization("COVERING_DOCTOR", authorizations.getFirst());
    }

    public DoctorActor requireTreatingDoctor(Admission admission) {
        DoctorActor actor = requireActiveDoctor();
        requireAdmissionScope(admission, actor);
        if (!isTreatingDoctor(admission.getId(), actor.doctorProfileId())) {
            throw denied();
        }
        return actor.withAuthorization("TREATING_DOCTOR", null);
    }

    public boolean isActiveDoctor(UUID doctorProfileId, UUID organizationId, UUID branchId) {
        return !jdbc.query("""
                select dp.id
                from users u
                join doctor_profiles dp on dp.user_id = u.id and dp.status = 'ACTIVE'
                join user_branches ub on ub.user_id = u.id
                    and ub.organization_id = ? and ub.branch_id = ? and ub.status = 'ACTIVE'
                join branches b on b.id = ub.branch_id
                    and b.organization_id = ub.organization_id and b.status = 'ACTIVE'
                join user_roles ur on ur.user_id = u.id
                    and ur.organization_id = u.organization_id and ur.status = 'ACTIVE'
                    and (ur.branch_id is null or ur.branch_id = ub.branch_id)
                join roles r on r.id = ur.role_id and r.code = 'DOCTOR' and r.status = 'ACTIVE'
                where dp.id = ? and u.organization_id = ?
                  and u.status = 'ACTIVE' and u.account_status = 'ACTIVE'
                """, (rs, row) -> rs.getObject("id", UUID.class),
                organizationId, branchId, doctorProfileId, organizationId).isEmpty();
    }

    public List<DoctorCandidateResponse> coveringDoctorCandidates(
            UUID organizationId, UUID branchId, UUID excludeProfileId) {
        return jdbc.query("""
                select dp.id, dp.specialization,
                       concat_ws(' ', u.first_name, u.middle_name, u.last_name) as doctor_name
                from users u
                join doctor_profiles dp on dp.user_id = u.id and dp.status = 'ACTIVE'
                join user_branches ub on ub.user_id = u.id
                    and ub.organization_id = ? and ub.branch_id = ? and ub.status = 'ACTIVE'
                join branches b on b.id = ub.branch_id
                    and b.organization_id = ub.organization_id and b.status = 'ACTIVE'
                join user_roles ur on ur.user_id = u.id
                    and ur.organization_id = u.organization_id and ur.status = 'ACTIVE'
                    and (ur.branch_id is null or ur.branch_id = ub.branch_id)
                join roles r on r.id = ur.role_id and r.code = 'DOCTOR' and r.status = 'ACTIVE'
                where u.organization_id = ? and u.status = 'ACTIVE' and u.account_status = 'ACTIVE'
                  and dp.id <> ?
                order by u.last_name, u.first_name, dp.id
                """, (rs, row) -> new DoctorCandidateResponse(
                rs.getObject("id", UUID.class), rs.getString("doctor_name"),
                rs.getString("specialization")), organizationId, branchId,
                organizationId, excludeProfileId);
    }

    private boolean isTreatingDoctor(UUID admissionId, UUID doctorProfileId) {
        Boolean assigned = jdbc.queryForObject("""
                select exists (
                    select 1 from admissions a
                    where a.id = ? and a.admitting_doctor_id = ?
                ) or exists (
                    select 1 from admission_doctors ad
                    where ad.admission_id = ? and ad.doctor_id = ?
                      and ad.status = 'ACTIVE' and upper(ad.role_type) = 'TREATING'
                )
                """, Boolean.class, admissionId, doctorProfileId, admissionId, doctorProfileId);
        return Boolean.TRUE.equals(assigned);
    }

    private static void requireAdmissionScope(Admission admission, DoctorActor actor) {
        if (admission == null || !Objects.equals(admission.getOrganizationId(), actor.organizationId())
                || !Objects.equals(admission.getBranchId(), actor.branchId())) {
            throw denied();
        }
    }

    private static AuthorizationException denied() {
        return new AuthorizationException("IPD_MEDICAL_CLEARANCE_ACCESS_DENIED",
                "An active doctor assigned to this admission is required");
    }

    public record DoctorActor(
            UUID userId,
            UUID doctorProfileId,
            UUID organizationId,
            UUID branchId,
            String authorizationType,
            UUID coveringAuthorizationId) {

        private DoctorActor withAuthorization(String type, UUID coveringId) {
            return new DoctorActor(userId, doctorProfileId, organizationId, branchId, type, coveringId);
        }
    }
}
