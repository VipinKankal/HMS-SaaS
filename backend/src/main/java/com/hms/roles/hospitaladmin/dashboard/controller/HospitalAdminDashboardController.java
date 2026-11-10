package com.hms.roles.hospitaladmin.dashboard.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.roles.hospitaladmin.dashboard.dto.HospitalAdminDashboardResponse;
import com.hms.roles.hospitaladmin.dashboard.service.HospitalAdminDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
@RequestMapping("/api/v1/staff")
public class HospitalAdminDashboardController {

    private final HospitalAdminDashboardService dashboardService;

    public HospitalAdminDashboardController(HospitalAdminDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<HospitalAdminDashboardResponse>> dashboard(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                dashboardService.dashboard(), "Staff dashboard retrieved", requestId));
    }
}
