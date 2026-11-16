package com.hms.modules.staff.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.staff.service.StaffProfessionalDetailsService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/staff")
public class StaffProfessionalDetailsController {
    private final StaffProfessionalDetailsService service;
    public StaffProfessionalDetailsController(StaffProfessionalDetailsService service) { this.service = service; }

    @GetMapping("/{staffId}/professional-details")
    public ApiResponse<Map<String, Object>> get(@PathVariable UUID staffId) {
        return ApiResponse.success(service.get(staffId), "Staff professional details retrieved", null);
    }
}
