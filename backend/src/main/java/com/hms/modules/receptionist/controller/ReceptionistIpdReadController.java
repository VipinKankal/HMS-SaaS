package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.dto.response.BedResponse;
import com.hms.modules.receptionist.service.ReceptionistIpdReadService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/receptionist/ipd")
public class ReceptionistIpdReadController {
    private final ReceptionistIpdReadService service;

    public ReceptionistIpdReadController(ReceptionistIpdReadService service) {
        this.service = service;
    }

    @GetMapping("/admissions")
    public ResponseEntity<ApiResponse<PageResponse<AdmissionResponse>>> admissions(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.admissions(status, page, size), "Branch admissions retrieved", requestId));
    }

    @GetMapping("/beds")
    public ResponseEntity<ApiResponse<PageResponse<BedResponse>>> beds(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.beds(status, page, size), "Branch beds retrieved", requestId));
    }
}
