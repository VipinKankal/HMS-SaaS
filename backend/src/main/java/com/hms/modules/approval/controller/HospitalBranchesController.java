package com.hms.modules.approval.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.branch.dto.response.BranchResponse;
import com.hms.modules.branch.mapper.BranchMapper;
import com.hms.security.AuthorizationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/super-admin/hospitals/{hospitalId}/branches")
public class HospitalBranchesController {

    private final BranchRepository branchRepository;
    private final AuthorizationService authorization;

    public HospitalBranchesController(BranchRepository branchRepository,
                                      AuthorizationService authorization) {
        this.branchRepository = branchRepository;
        this.authorization = authorization;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<BranchResponse>>> listBranches(
            @PathVariable UUID hospitalId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Branch> branches = branchRepository.findByOrganizationIdOrderByNameAsc(hospitalId);
        List<BranchResponse> responses = branches.stream()
                .map(BranchMapper::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(responses, "Branches retrieved", requestId));
    }
}
