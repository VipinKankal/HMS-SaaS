package com.hms.modules.approval.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.onboarding.dto.response.BranchOnboardingResponse;
import com.hms.modules.onboarding.service.BranchOnboardingService;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.AuthorizationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin/branch-setup")
public class BranchSetupController {

    private final BranchOnboardingService onboardingService;
    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorization;

    public BranchSetupController(BranchOnboardingService onboardingService,
            OrganizationRepository organizationRepository,
            AuthorizationService authorization) {
        this.onboardingService = onboardingService;
        this.organizationRepository = organizationRepository;
        this.authorization = authorization;
    }

    @GetMapping("/eligible-hospitals")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Organization>>> getEligibleHospitals(
            @RequestAttribute(required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        List<Organization> hospitals = organizationRepository.findByStatusOrderByNameAsc("ACTIVE");
        return ResponseEntity.ok(ApiResponse.success(hospitals, "Eligible hospitals retrieved", requestId));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<BranchOnboardingResponse>>> listSetups(
            @RequestAttribute(required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        List<BranchOnboardingResponse> setups = onboardingService.listForManagement();
        return ResponseEntity.ok(ApiResponse.success(setups, "Branch setups retrieved", requestId));
    }

    @GetMapping("/{setupId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<BranchOnboardingResponse>> getSetup(
            @PathVariable UUID setupId,
            @RequestAttribute(required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        BranchOnboardingResponse setup = onboardingService.getForManagement(setupId);
        return ResponseEntity.ok(ApiResponse.success(setup, "Branch setup retrieved", requestId));
    }
}
