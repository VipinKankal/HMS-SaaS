package com.hms.modules.staff.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.staff.service.StaffProfessionalDetailsService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@io.swagger.v3.oas.annotations.tags.Tag(name = "staff")
@RestController
@RequestMapping("/api/v1/staff")
public class StaffProfessionalDetailsController {
    private final StaffProfessionalDetailsService service;
    public StaffProfessionalDetailsController(StaffProfessionalDetailsService service) { this.service = service; }

    @io.swagger.v3.oas.annotations.Operation(summary = "get Staff Professional Details", description = "get Staff Professional Details. Service authorization checks include USER_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{staffId}/professional-details")
    public ApiResponse<Map<String, Object>> get(@PathVariable UUID staffId) {
        return ApiResponse.success(service.get(staffId), "Staff professional details retrieved", null);
    }
}
