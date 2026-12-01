package com.hms.modules.ipd.controller;

import com.hms.common.response.ApiResponse;
import com.hms.modules.ipd.service.FacilitySetupService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/facility-setup")
public class FacilitySetupController {
    private final FacilitySetupService service;

    public FacilitySetupController(FacilitySetupService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<FacilitySetupService.Setup>> get() {
        return ResponseEntity.ok(ApiResponse.success(service.get(), "Facility setup retrieved", null));
    }

    @PostMapping("/complete")
    public ResponseEntity<ApiResponse<FacilitySetupService.Setup>> complete() {
        FacilitySetupService.Setup setup = service.complete();
        return ResponseEntity.ok(ApiResponse.success(
                setup,
                "SETUP_COMPLETED".equals(setup.setupStatus()) ? "Facility setup completed" : "Facility setup requirements are incomplete",
                null));
    }
}
