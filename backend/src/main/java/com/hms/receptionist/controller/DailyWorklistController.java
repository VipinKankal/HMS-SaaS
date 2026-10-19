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
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/receptionist/worklist")
public class DailyWorklistController {

    private final DailyWorklistService service;

    public DailyWorklistController(DailyWorklistService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Worklist Daily Worklist", description = "get Worklist Daily Worklist. Service authorization checks include RECEP_WORKLIST_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<DailyWorklistResponse>> getWorklist(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.getWorklist(), "Worklist retrieved", requestId));
    }
}
