package com.hms.roles.receptionist.dashboard.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.roles.receptionist.dashboard.dto.ReceptionistDashboardResponse;
import com.hms.roles.receptionist.dashboard.service.ReceptionistDashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
@RequestMapping("/api/v1/receptionist")
public class ReceptionistDashboardController {

    private final ReceptionistDashboardService service;

    public ReceptionistDashboardController(ReceptionistDashboardService service) {
        this.service = service;
    }
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<ReceptionistDashboardResponse>> dashboard(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getDashboard(), "Dashboard data retrieved", requestId));
    }
}
