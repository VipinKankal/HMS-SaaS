package com.hms.modules.ipd.controller;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.BulkRoomRequest;
import com.hms.modules.ipd.dto.request.ConfigurationStatusRequest;
import com.hms.modules.ipd.dto.request.CatalogRemovalRequest;
import com.hms.modules.ipd.dto.response.CatalogDependencyResponse;
import com.hms.modules.ipd.dto.response.RoomResponse;
import com.hms.modules.ipd.service.RoomService;
@RestController
@RequestMapping("/api/v1/rooms")
public class RoomController {

    private final RoomService service;

    public RoomController(RoomService service) {
        this.service = service;
    }
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RoomResponse>>> list(
            @RequestParam(required = false) UUID wardId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String roomType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.list(wardId, status, roomType, search, page, size), "Rooms retrieved", requestId));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RoomResponse>> get(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.get(id), "Room retrieved", requestId));
    }
    @GetMapping("/{id}/dependencies")
    public ResponseEntity<ApiResponse<CatalogDependencyResponse>> dependencies(
            @PathVariable UUID id,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.dependencies(id), "Room dependencies retrieved", requestId));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<RoomResponse>> create(
            @Valid @RequestBody RoomRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(request), "Room created", requestId));
    }
    @PostMapping("/bulk")
    public ResponseEntity<ApiResponse<java.util.List<RoomResponse>>> createBulk(
            @Valid @RequestBody BulkRoomRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.createBulk(request), "Rooms created", requestId));
    }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RoomResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody RoomRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.update(id, request), "Room updated", requestId));
    }
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<RoomResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody ConfigurationStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.changeStatus(id, request.status(), request.reason()), "Room status updated", requestId));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<RoomResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody CatalogRemovalRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.delete(id, request.reason()), "Room removed", requestId));
    }
    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(
            @PathVariable UUID id) {
        service.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
}
