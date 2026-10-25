package com.hms.modules.laboratory.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.laboratory.dto.request.LabTestMasterBulkUpdateRequest;
import com.hms.modules.laboratory.dto.request.LabTestMasterRequest;
import com.hms.modules.laboratory.dto.request.LabTestMasterStatusUpdateRequest;
import com.hms.modules.laboratory.dto.response.LabTestMasterResponse;
import com.hms.modules.laboratory.service.LabTestMasterService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping({"/api/v1/lab-test-masters", "/api/v1/lab/tests"})
public class LabTestMasterController {

    private final LabTestMasterService service;

    public LabTestMasterController(LabTestMasterService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Lab Test Master", description = "list Lab Test Master. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LabTestMasterResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, page, size), "Lab test masters retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Lab Test Master", description = "get Lab Test Master. Service authorization checks include DOCTOR, HOSPITAL_ADMIN, HOSPITAL_OWNER, LAB_STAFF, LAB_TECHNICIAN, RECEPTIONIST. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Lab test master retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Lab Test Master", description = "create Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> create(
            @Valid @RequestBody LabTestMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Lab test masters created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Bulk Lab Test Masters", description = "create Bulk Lab Test Masters. Atomic all-or-nothing bulk creation. Requires HOSPITAL_ADMIN.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping("/bulk")
    public ResponseEntity<ApiResponse<List<LabTestMasterResponse>>> createBulk(
            @Valid @RequestBody BulkLabTestMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createBulk(request.items()), "Lab tests created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Lab Test Master", description = "update Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestMasterRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Lab test master updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "update Status Lab Test Master", description = "update Status Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestMasterStatusUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.setStatus(id, request.status()), "Lab test master status updated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "delete Lab Test Master", description = "delete Lab Test Master. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<LabTestMasterResponse>> delete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.delete(id), "Lab test master deactivated", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "bulk update Lab Test Masters", description = "bulk update Lab Test Masters. Allowed metadata fields only; price/discount/tax rejected. Requires HOSPITAL_ADMIN.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PatchMapping("/bulk")
    public ResponseEntity<ApiResponse<List<LabTestMasterResponse>>> updateBulk(
            @Valid @RequestBody BulkLabTestMasterUpdateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.updateBulk(request.items()), "Lab tests bulk updated", requestId));
    }
    public record BulkLabTestMasterRequest(@NotEmpty(message = "at least one test is required")
                                           @Valid List<@Valid LabTestMasterRequest> items) { }
    public record BulkLabTestMasterUpdateRequest(@NotEmpty(message = "at least one test is required")
                                                 @Valid List<@Valid LabTestMasterBulkUpdateRequest> items) { }
}
