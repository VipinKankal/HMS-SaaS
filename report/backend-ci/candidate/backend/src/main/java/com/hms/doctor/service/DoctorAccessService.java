package com.hms.doctor.service;


import org.springframework.stereotype.Service;
import java.util.UUID;

import com.hms.audit.service.AuditService;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.security.AuthorizationService;
import com.hms.doctor.entity.DoctorProfile;
import com.hms.doctor.repository.DoctorProfileRepository;
import com.hms.user.repository.UserRepository;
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
    public void permission(String permission) { auth.requirePermission(permission); }
    public void requireUser(UUID id) {
        users.findById(id).filter(u -> organization().equals(u.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
    }
    public void requireDoctor(UUID id) {
        permission("DOCTOR_VIEW");
        DoctorProfile doctor = doctors.findById(id).orElseThrow(() -> new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found"));
        requireUser(doctor.getUserId());
    }
    public void requireBranch(UUID id) {
        if (!branch().equals(id)) throw new ResourceNotFoundException("DOCTOR_RESOURCE_NOT_FOUND", "Doctor resource not found");
    }
    public void audit(String type, UUID id) {
        audit.record(AuditService.AuditEntry.of("DOCTOR", type.toUpperCase(java.util.Locale.ROOT) + "_CHANGED", type, id));
    }
}
