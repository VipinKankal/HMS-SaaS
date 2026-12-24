package com.hms.modules.appointment.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.appointment.service.DoctorConsultationWorkflowService;
import com.hms.modules.clinical.dto.request.ConsultationRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor/appointments")
public class DoctorAppointmentController {
    private final DoctorConsultationWorkflowService workflow;

    public DoctorAppointmentController(DoctorConsultationWorkflowService workflow) {
        this.workflow = workflow;
    }

    @GetMapping("/{appointmentId}/consultation")
    public ApiResponse<DoctorConsultationWorkflowService.Workspace> consultation(
            @PathVariable UUID appointmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(workflow.get(appointmentId),"Doctor consultation loaded",requestId);
    }

    @PostMapping("/{appointmentId}/start")
    public ApiResponse<DoctorConsultationWorkflowService.Workspace> start(
            @PathVariable UUID appointmentId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(workflow.start(appointmentId),"Consultation started",requestId);
    }

    @PutMapping("/{appointmentId}/consultation")
    public ApiResponse<DoctorConsultationWorkflowService.Workspace> saveDraft(
            @PathVariable UUID appointmentId,@Valid @RequestBody ConsultationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(workflow.saveDraft(appointmentId,request),"Consultation draft saved",requestId);
    }

    @PostMapping("/{appointmentId}/complete")
    public ApiResponse<DoctorConsultationWorkflowService.Workspace> complete(
            @PathVariable UUID appointmentId,
            @Valid @RequestBody(required = false) ConsultationRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(workflow.complete(appointmentId, request),"Consultation completed",requestId);
    }
}
