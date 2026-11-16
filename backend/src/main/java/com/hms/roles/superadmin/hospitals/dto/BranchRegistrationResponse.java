package com.hms.roles.superadmin.hospitals.dto;

import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.invitation.dto.response.HospitalOwnerInvitationResponse;
import java.util.List;

public record BranchRegistrationResponse(List<BranchResponse> branches,
                                         HospitalOwnerInvitationResponse ownerInvitation) { }
