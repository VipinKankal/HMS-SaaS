package com.hms.modules.doctor.service;


import org.springframework.stereotype.Service;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.user.repository.UserRepository;
@Service
public class DoctorAccessService {
    private final AuthorizationService auth;
    private final DoctorProfileRepository doctors;
    private final UserRepository users;
    private final AuditService audit;
    public DoctorAccessService(AuthorizationService auth, DoctorProfileRepository doctors, UserRepository users, AuditService audit) {
        this.auth=auth; this.doctors=doctors; this.users=users; this.audit=audit;
    }
    public UUID organization() { return auth.requireOrganizationId(); }
    public UUID branch() { return auth.requireBranchId(); }
    public boolean isSuperAdmin() { return auth.hasRole("SUPER_ADMIN"); }
    public void permission(String permission) { auth.requirePermission(permission); }
    public void requireFeePublication() {
        auth.requireRole("HOSPITAL_OWNER");
        throw new com.hms.common.exception.BusinessValidationException("PAIRED_FEE_PUBLICATION_REQUIRED",
                "Use Doctor Fee Management preview and publish to create immutable consultation and follow-up fees together");
    }
    public void requireUser(UUID id) {
        users.findById(id).filter(u -> organization().equals(u.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }
    public void requireDoctor(UUID id) {
        permission("DOCTOR_VIEW");
        DoctorProfile doctor = doctors.findById(id).orElseThrow(() -> new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found"));
        requireUser(doctor.getUserId());
        if (!isSuperAdmin()
                && !doctors.existsByIdAndOrganizationAndBranch(id, organization(), branch())) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
    }
    public void requireBranch(UUID id) {
        if (!branch().equals(id)) throw new ResourceNotFoundException("DOCTOR_RESOURCE_NOT_FOUND", "Doctor resource not found");
    }
    public void audit(String type, UUID id) {
        audit.record(AuditService.AuditEntry.of("DOCTOR", type.toUpperCase(java.util.Locale.ROOT) + "_CHANGED", type, id));
    }
}
