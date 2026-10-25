package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.receptionist.dto.response.ReceptionistPatientDirectoryRow;
import com.hms.modules.receptionist.service.ReceptionistPatientDirectoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/receptionist/patient-directory")
public class ReceptionistPatientDirectoryController {
    private final ReceptionistPatientDirectoryService service;

    public ReceptionistPatientDirectoryController(ReceptionistPatientDirectoryService service) {
        this.service = service;
    }

    @io.swagger.v3.oas.annotations.Operation(summary = "list Receptionist Patient Directory", description = "list Receptionist Patient Directory. Service authorization checks include RECEP_PATIENT_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ReceptionistPatientDirectoryRow>>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.list(q, status, page, size),
                "Branch patient directory retrieved", requestId));
    }
}
