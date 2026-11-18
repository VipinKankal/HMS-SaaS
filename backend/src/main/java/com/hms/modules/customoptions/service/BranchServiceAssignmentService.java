package com.hms.modules.customoptions.service;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.customoptions.dto.BranchServiceAssignmentRequest;
import com.hms.modules.customoptions.dto.BranchServiceAssignmentResponse;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.UUID;

@Service
public class BranchServiceAssignmentService {
    private final JdbcTemplate jdbc;
    private final AuthorizationService authorization;

    public BranchServiceAssignmentService(JdbcTemplate jdbc, AuthorizationService authorization) {
        this.jdbc = jdbc;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public List<BranchServiceAssignmentResponse> list(UUID branchId, UUID serviceId) {
        authorization.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        StringBuilder sql = new StringBuilder("select a.id,a.service_id,s.code,s.name,a.branch_id,b.name,a.availability_status "
                + "from branch_service_assignments a join service_masters s on s.id=a.service_id "
                + "join branches b on b.id=a.branch_id where a.organization_id=? ");
        UUID org = authorization.requireOrganizationId();
        List<Object> args = new ArrayList<>(List.of(org));
        if (branchId != null) {
            sql.append("and a.branch_id=? ");
            args.add(branchId);
        }
        if (serviceId != null) {
            sql.append("and a.service_id=? ");
            args.add(serviceId);
        }
        sql.append("order by s.name,b.name");
        return jdbc.query(sql.toString(), (rs, row) -> new BranchServiceAssignmentResponse(
                rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3), rs.getString(4),
                rs.getObject(5, UUID.class), rs.getString(6), rs.getString(7)), args.toArray());
    }

    @Transactional
    public List<BranchServiceAssignmentResponse> assign(BranchServiceAssignmentRequest request) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID org = authorization.requireOrganizationId();
        UUID user = authorization.currentUserId();
        String status = request.availabilityStatus() == null ? "ACTIVE" : request.availabilityStatus().trim().toUpperCase(Locale.ROOT);
        if (!List.of("ACTIVE", "INACTIVE").contains(status)) throw new IllegalArgumentException("Availability status must be ACTIVE or INACTIVE");
        if (jdbc.queryForObject("select count(*) from service_masters where id=? and organization_id=?", Integer.class, request.serviceId(), org) != 1)
            throw new ResourceNotFoundException("SERVICE_MASTER_NOT_FOUND", "Service not found in this hospital");
        for (UUID branchId : request.targetBranchIds()) {
            if (jdbc.queryForObject("select count(*) from user_branches ub join branches b on b.id=ub.branch_id where ub.user_id=? and ub.branch_id=? and ub.organization_id=? and ub.status='ACTIVE' and b.organization_id=?", Integer.class, user, branchId, org, org) != 1)
                throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED", "Target branch is not authorized");
            try {
                jdbc.update("insert into branch_service_assignments(id,organization_id,branch_id,service_id,availability_status,assigned_by) values(?,?,?,?,?,?)",
                        UUID.randomUUID(), org, branchId, request.serviceId(), status, user);
            } catch (org.springframework.dao.DuplicateKeyException ex) {
                throw new ConflictException("BRANCH_ASSIGNMENT_EXISTS", "Service is already assigned to one of the selected branches");
            }
        }
        return list(null, request.serviceId());
    }

    @Transactional
    public BranchServiceAssignmentResponse status(UUID id, String value) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String status = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ACTIVE", "INACTIVE").contains(status)) throw new IllegalArgumentException("Availability status must be ACTIVE or INACTIVE");
        int updated = jdbc.update("update branch_service_assignments set availability_status=?,updated_at=now() where id=? and organization_id=?", status, id, authorization.requireOrganizationId());
        if (updated == 0) throw new ResourceNotFoundException("BRANCH_ASSIGNMENT_NOT_FOUND", "Branch assignment not found");
        return list(null, null).stream().filter(row -> row.id().equals(id)).findFirst().orElseThrow();
    }
}
