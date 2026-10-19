package com.hms.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.receptionist.dto.request.ReceptionistTaskCreateRequest;
import com.hms.receptionist.dto.response.ReceptionistTaskResponse;
import com.hms.receptionist.service.ReceptionistTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
@io.swagger.v3.oas.annotations.tags.Tag(name = "receptionist")
@RestController
@RequestMapping("/api/v1/receptionist-tasks")
public class ReceptionistTaskController {

    private final ReceptionistTaskService service;

    public ReceptionistTaskController(ReceptionistTaskService service) {
        this.service = service;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Receptionist Task", description = "list Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ReceptionistTaskResponse>>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID assignedTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(status, assignedTo, page, size), "Tasks retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "get Receptionist Task", description = "get Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Task retrieved", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "create Receptionist Task", description = "create Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> create(
            @Valid @RequestBody ReceptionistTaskCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Task created", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "complete Receptionist Task", description = "complete Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> complete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(id), "Task completed", requestId));
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "cancel Receptionist Task", description = "cancel Receptionist Task. Service authorization checks include RECEP_TASK_VIEW. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Task cancelled", requestId));
    }
}
