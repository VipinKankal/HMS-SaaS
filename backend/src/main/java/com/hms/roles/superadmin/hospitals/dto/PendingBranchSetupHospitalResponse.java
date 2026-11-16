package com.hms.roles.superadmin.hospitals.dto;

import java.util.UUID;

public record PendingBranchSetupHospitalResponse(UUID id, String name, String code, String city,
        String hospitalType, String branchSetupStatus) { }
