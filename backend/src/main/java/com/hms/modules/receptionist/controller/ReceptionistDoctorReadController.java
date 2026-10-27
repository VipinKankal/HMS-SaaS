package com.hms.modules.receptionist.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.doctor.dto.response.DoctorProfileResponse;
import com.hms.modules.doctor.dto.response.DoctorScheduleResponse;
import com.hms.modules.receptionist.service.ReceptionistDoctorReadService;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/receptionist/doctors")
public class ReceptionistDoctorReadController {
    private final ReceptionistDoctorReadService service;

    public ReceptionistDoctorReadController(ReceptionistDoctorReadService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<DoctorProfileResponse>>> list(
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.list(status, page, size), "Branch doctors retrieved", requestId));
    }

    @GetMapping("/{doctorId}/schedules")
    public ResponseEntity<ApiResponse<PageResponse<DoctorScheduleResponse>>> schedules(@PathVariable UUID doctorId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.schedules(doctorId, page, size), "Doctor schedules retrieved", requestId));
    }
}
