package com.hms.doctor;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctors")
public class DoctorLeaveController {

    private final DoctorLeaveService service;

    public DoctorLeaveController(DoctorLeaveService service) {
        this.service = service;
    }

    @GetMapping("/{doctorId}/leaves")
    public ResponseEntity<ApiResponse<PageResponse<DoctorLeaveResponse>>> list(
            @PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(
                service.listByDoctor(doctorId, page, size), "Leaves retrieved", requestId));
    }

    @PostMapping("/{doctorId}/leaves")
    public ResponseEntity<ApiResponse<DoctorLeaveResponse>> create(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorLeaveRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.create(doctorId, request), "Leave created", requestId));
    }

    @DeleteMapping("/{doctorId}/leaves/{leaveId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID doctorId,
            @PathVariable UUID leaveId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.delete(doctorId, leaveId);
        return ResponseEntity.noContent().build();
    }
}
