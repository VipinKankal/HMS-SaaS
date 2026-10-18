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

@Tag(name = "10 Receptionist - Tasks")
@RestController
@RequestMapping("/api/v1/receptionist-tasks")
public class ReceptionistTaskController {

    private final ReceptionistTaskService service;

    public ReceptionistTaskController(ReceptionistTaskService service) {
        this.service = service;
    }

    @Operation(summary = "List receptionist tasks")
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

    @Operation(summary = "Get receptionist task")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Task retrieved", requestId));
    }

    @Operation(summary = "Create receptionist task")
    @PostMapping
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> create(
            @Valid @RequestBody ReceptionistTaskCreateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Task created", requestId));
    }

    @Operation(summary = "Complete receptionist task")
    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> complete(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.complete(id), "Task completed", requestId));
    }

    @Operation(summary = "Cancel receptionist task")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<ReceptionistTaskResponse>> cancel(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.cancel(id), "Task cancelled", requestId));
    }
}
