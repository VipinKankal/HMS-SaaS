package com.hms.modules.appointment.controller;
import com.hms.modules.appointment.service.FollowUpEligibilityService;
import com.hms.security.AuthorizationService;
import com.hms.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/doctor-fees")
public class FollowUpEligibilityController {
    private final FollowUpEligibilityService service;
    private final AuthorizationService auth;
    public FollowUpEligibilityController(FollowUpEligibilityService service,AuthorizationService auth) {this.service=service;this.auth=auth;}
    @GetMapping("/follow-up-eligibility")
    public ApiResponse<FollowUpEligibilityService.Eligibility> eligibility(@RequestParam UUID patientId,@RequestParam UUID doctorId,
            @RequestParam(required=false) Instant scheduledAt) {
        auth.requirePermission("APPOINTMENT_CREATE");
        return ApiResponse.success(service.evaluate(patientId,doctorId,scheduledAt==null?Instant.now():scheduledAt),"Follow-up eligibility",null);
    }
    @PostMapping("/follow-up-restrictions")
    public ApiResponse<String> restrict(@RequestBody FollowUpEligibilityService.Restriction request) {
        service.restrict(request); return ApiResponse.success("Saved","Patient follow-up restriction saved",null);
    }
}
