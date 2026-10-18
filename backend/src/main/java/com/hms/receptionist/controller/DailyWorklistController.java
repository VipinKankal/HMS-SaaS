package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.response.DailyWorklistResponse;
import com.hms.receptionist.service.DailyWorklistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "10 Receptionist - Daily Worklist")
@RestController
@RequestMapping("/api/v1/receptionist/worklist")
public class DailyWorklistController {

    private final DailyWorklistService service;

    public DailyWorklistController(DailyWorklistService service) {
        this.service = service;
    }

    @Operation(summary = "Daily worklist", description = "Aggregated branch-scoped daily worklist for receptionist")
    @GetMapping
    public ResponseEntity<ApiResponse<DailyWorklistResponse>> getWorklist(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getWorklist(), "Worklist retrieved", requestId));
    }
}
