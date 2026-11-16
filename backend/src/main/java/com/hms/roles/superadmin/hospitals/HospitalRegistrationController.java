package com.hms.roles.superadmin.hospitals;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.common.pagination.PageRequests;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.roles.superadmin.hospitals.dto.PendingBranchSetupHospitalResponse;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationRequest;
import com.hms.roles.superadmin.hospitals.dto.HospitalRegistrationResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/super-admin/hospital-registrations")
public class HospitalRegistrationController {
    private final HospitalRegistrationService service;
    private final OrganizationRepository organizations;
    private final AuthorizationService authorization;
    public HospitalRegistrationController(HospitalRegistrationService service, OrganizationRepository organizations,
            AuthorizationService authorization) {
        this.service = service; this.organizations = organizations; this.authorization = authorization;
    }

    @GetMapping("/pending-branch-setup")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<PendingBranchSetupHospitalResponse>>> pendingBranchSetup(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("SUPER_ADMIN");
        var result = organizations.findBranchSetupHospitals(Organization.REGISTRATION_COMPLETED,
                Organization.SETUP_PENDING, search.trim(), PageRequests.of(page, size, Sort.by("name", "id")));
        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(result,
                hospital -> new PendingBranchSetupHospitalResponse(hospital.getId(), hospital.getName(),
                        hospital.getCode(), hospital.getCity(), hospital.getHospitalType(),
                        hospital.getHospitalSetupStatus())), "Pending branch setup hospitals retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<HospitalRegistrationResponse>> register(
            @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody HospitalRegistrationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.register(key, request), "Hospital registered", requestId));
    }
}
