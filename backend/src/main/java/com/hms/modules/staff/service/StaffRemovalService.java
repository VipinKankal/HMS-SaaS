package com.hms.modules.staff.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.staff.dto.request.StaffAccountStatusRequest;
import com.hms.modules.staff.dto.request.StaffProfileUpdateRequest;
import com.hms.modules.staff.dto.request.StaffRemovalRequest;
import com.hms.modules.staff.dto.response.StaffProfileResponse;
import com.hms.security.AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Soft-removes a staff account by retaining its history and revoking login access. */
@Service
public class StaffRemovalService {
    private final StaffDirectoryService directoryService;
    private final StaffAccessService accessService;
    private final AuthorizationService authorizationService;

    public StaffRemovalService(StaffDirectoryService directoryService,
                               StaffAccessService accessService,
                               AuthorizationService authorizationService) {
        this.directoryService = directoryService;
        this.accessService = accessService;
        this.authorizationService = authorizationService;
    }

    @Transactional
    public StaffProfileResponse remove(UUID staffId, StaffRemovalRequest request) {
        authorizationService.requirePermission("USER_DISABLE");
        authorizationService.requirePermission("USER_UPDATE");
        if (request.reason() == null || request.reason().isBlank()) {
            throw new BusinessValidationException("STAFF_REMOVAL_REASON_REQUIRED", "A removal reason is required");
        }
        StaffProfileResponse staff = directoryService.getProfile(staffId);
        UUID departmentId = staff.departments() == null || staff.departments().isEmpty()
                ? null : staff.departments().get(0).departmentId();
        StaffProfileResponse updated = directoryService.updateProfile(staffId, new StaffProfileUpdateRequest(
                staff.firstName(), staff.middleName(), staff.lastName(), staff.email(), staff.phone(),
                staff.employeeCode(), departmentId, "INACTIVE", request.reason().trim()));
        if (!StaffAccessService.STATUS_DISABLED.equals(updated.accountStatus())) {
            accessService.updateAccountStatus(staffId,
                    new StaffAccountStatusRequest("DISABLED", request.reason().trim()));
        }
        return directoryService.getProfile(staffId);
    }
}
