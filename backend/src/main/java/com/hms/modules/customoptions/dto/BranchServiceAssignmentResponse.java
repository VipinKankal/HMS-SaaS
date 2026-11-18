package com.hms.modules.customoptions.dto;

import java.util.UUID;

public record BranchServiceAssignmentResponse(UUID id, UUID serviceId, String serviceCode, String serviceName,
                                              UUID branchId, String branchName, String availabilityStatus) { }
