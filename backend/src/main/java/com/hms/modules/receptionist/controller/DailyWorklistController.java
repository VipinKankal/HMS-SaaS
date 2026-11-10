package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.dto.response.DailyWorklistResponse;
import com.hms.modules.receptionist.service.DailyWorklistService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
@RequestMapping("/api/v1/receptionist/worklist")
public class DailyWorklistController {

    private final DailyWorklistService service;

    public DailyWorklistController(DailyWorklistService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<DailyWorklistResponse>> getWorklist(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getWorklist(), "Worklist retrieved", requestId));
    }
}
