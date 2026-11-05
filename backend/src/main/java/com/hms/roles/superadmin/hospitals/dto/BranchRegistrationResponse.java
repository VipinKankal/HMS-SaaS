package com.hms.roles.superadmin.hospitals.dto;

import com.hms.modules.branch.dto.response.BranchResponse;
import java.util.List;

public record BranchRegistrationResponse(List<BranchResponse> branches) { }
