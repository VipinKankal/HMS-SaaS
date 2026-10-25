package com.hms.modules.appointment.controller;
import com.hms.modules.appointment.service.FollowUpEligibilityService;
import com.hms.security.AuthorizationService;
import com.hms.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Appointments")
@RestController
@RequestMapping("/api/v1/doctor-fees")
public class FollowUpEligibilityController {
    private final FollowUpEligibilityService service;
    private final AuthorizationService auth;
    public FollowUpEligibilityController(FollowUpEligibilityService service,AuthorizationService auth) {this.service=service;this.auth=auth;}
    @io.swagger.v3.oas.annotations.Operation(summary = "eligibility Follow Up Eligibility", description = "eligibility Follow Up Eligibility. Service authorization checks include APPOINTMENT_CREATE. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/follow-up-eligibility")
    public ApiResponse<FollowUpEligibilityService.Eligibility> eligibility(@RequestParam UUID patientId,@RequestParam UUID doctorId,
            @RequestParam(required=false) Instant scheduledAt) {
        auth.requirePermission("APPOINTMENT_CREATE");
        return ApiResponse.success(service.evaluate(patientId,doctorId,scheduledAt==null?Instant.now():scheduledAt),"Follow-up eligibility",null);
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "restrict Follow Up Eligibility", description = "restrict Follow Up Eligibility. Service authorization checks include DOCTOR. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/follow-up-restrictions")
    public ApiResponse<String> restrict(@RequestBody FollowUpEligibilityService.Restriction request) {
        service.restrict(request); return ApiResponse.success("Saved","Patient follow-up restriction saved",null);
    }
}
