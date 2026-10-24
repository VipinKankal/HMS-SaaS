package com.hms.modules.clinical.service;

import org.springframework.stereotype.Service;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
@Service
public class ClinicalAccessService {
    private final AuthorizationService authorization;
    private final OpdVisitRepository visits;
    private final AuditService audit;
    private final com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy;
    public ClinicalAccessService(AuthorizationService authorization, OpdVisitRepository visits, AuditService audit,
                                 com.hms.modules.staff.service.StaffClinicalCredentialPolicy credentialPolicy) {
        this.authorization = authorization; this.visits = visits; this.audit = audit;
        this.credentialPolicy = credentialPolicy;
    }
    public OpdVisit requireVisit(UUID id, String permission) {
        authorization.requirePermission(permission);
        if ("CONSULTATION_COMPLETE".equals(permission)) credentialPolicy.requireVerified(authorization.currentUserId());
        return visits.findById(id).filter(v -> authorization.requireOrganizationId().equals(v.getOrganizationId())
                        && authorization.requireBranchId().equals(v.getBranchId()))
                .orElseThrow(() -> new ResourceNotFoundException("OPD_VISIT_NOT_FOUND", "Visit not found"));
    }
    public UUID userId() { return authorization.currentUserId(); }
    public void requireDraft(String status) {
        if (!"DRAFT".equals(status) && !"IN_PROGRESS".equals(status))
            throw new InvalidStateTransitionException("Finalized clinical content requires an amendment");
    }
    public void audit(String action, String type, UUID id, UUID patient, Object before, Object after) {
        audit.record(AuditService.AuditEntry.of("CLINICAL", action, type, id).withPatient(patient).withSnapshot(before, after));
    }
}
