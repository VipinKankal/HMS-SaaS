package com.hms.modules.staff.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.staff.service.StaffProfessionalDetailsService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/staff")
@io.swagger.v3.oas.annotations.tags.Tag(name = "staff")
public class StaffProfessionalDetailsController {
    private final StaffProfessionalDetailsService service;
    public StaffProfessionalDetailsController(StaffProfessionalDetailsService service) { this.service = service; }

    @GetMapping("/{staffId}/professional-details")
    @io.swagger.v3.oas.annotations.Operation(summary = "Read authorized staff professional details",
            description = "Requires USER_VIEW and tenant/branch authorization. Does not expose identity documents.")
    public ApiResponse<Map<String, Object>> get(@PathVariable UUID staffId) {
        return ApiResponse.success(service.get(staffId), "Staff professional details retrieved", null);
    }
}
