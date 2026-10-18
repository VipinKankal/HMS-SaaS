package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.response.ReceptionistDashboardResponse;
import com.hms.receptionist.service.ReceptionistDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "06 Receptionist - Dashboard")
@RestController
@RequestMapping("/api/v1/receptionist")
public class ReceptionistDashboardController {

    private final ReceptionistDashboardService service;

    public ReceptionistDashboardController(ReceptionistDashboardService service) {
        this.service = service;
    }

    @Operation(summary = "Receptionist dashboard", description = "Aggregated receptionist dashboard data for today")
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<ReceptionistDashboardResponse>> dashboard(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getDashboard(), "Dashboard data retrieved", requestId));
    }
}
