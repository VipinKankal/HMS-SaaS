package com.hms.modules.timeline.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.timeline.service.TimelineService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin")
public class TimelineController {

    private final TimelineService service;

    public TimelineController(TimelineService service) {
        this.service = service;
    }

    @GetMapping("/hospitals/{hospitalId}/timelines")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getHospitalTimelines(
            @PathVariable UUID hospitalId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<Map<String, Object>> registration = service.getHospitalRegistrationTimeline(hospitalId);
        List<Map<String, Object>> owner = service.getOwnerAccountTimeline(hospitalId);
        List<Map<String, Object>> url = service.getPrivateUrlTimeline(hospitalId);
        List<Map<String, Object>> branch = service.getBranchSetupsForHospital(hospitalId);
        List<Map<String, Object>> email = service.getEmailDeliveryTimeline(hospitalId);
        List<Map<String, Object>> subscription = service.getSubscriptionAndAdminActivationTimeline(hospitalId);
        Map<String, Object> combined = new java.util.HashMap<>();
        combined.put("registration", registration);
        combined.put("owner", owner);
        combined.put("url", url);
        combined.put("branch", branch);
        combined.put("email", email);
        combined.put("subscription", subscription);
        return ResponseEntity.ok(ApiResponse.success(combined, "Hospital timelines retrieved", requestId));
    }

    @GetMapping("/hospitals/{hospitalId}/audit-events")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getHospitalAuditEvents(
            @PathVariable UUID hospitalId,
            @RequestParam(required = false) UUID correlationId,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<Map<String, Object>> events = service.getUnifiedAuditEvents(hospitalId, branchId, actorId,
                correlationId, page, size);
        return ResponseEntity.ok(ApiResponse.success(events, "Audit events retrieved", requestId));
    }

    @GetMapping("/branches/{branchId}/timeline")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getBranchTimeline(
            @PathVariable UUID branchId,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        List<Map<String, Object>> timeline = service.getBranchSetupAndApprovalTimeline(branchId);
        return ResponseEntity.ok(ApiResponse.success(timeline, "Branch timeline retrieved", requestId));
    }
}
