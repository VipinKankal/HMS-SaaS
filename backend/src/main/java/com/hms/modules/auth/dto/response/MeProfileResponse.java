package com.hms.modules.auth.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record MeProfileResponse(
        UUID accountId,
        String fullName,
        String email,
        String mobile,
        String employeeCode,
        String gender,
        LocalDate dateOfBirth,
        String alternateMobile,
        String alternateEmail,
        String residentialAddress,
        String emergencyContact,
        String designation,
        String employmentType,
        LocalDate joiningDate,
        String preferredLanguage,
        String timeZone,
        String dateFormat,
        boolean profilePhotoAvailable,
        String accountStatus,
        Instant accountCreated,
        Instant lastLogin,
        String role,
        UUID organizationId,
        String hospitalName,
        String hospitalCode,
        String organizationStatus,
        String ownerName,
        String ownerEmail,
        String ownerMobile,
        UUID branchId,
        String branchName,
        String branchCode,
        String branchStatus,
        String branchAddress,
        String department,
        String workUnit,
        String reportingManager
) { }
