package com.hms.modules.audit.controller;

import org.springframework.web.bind.annotation.*;

import com.hms.modules.audit.dto.response.AuditLogResponse;
import com.hms.modules.audit.service.AuditQueryService;
import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditController {
    private final AuditQueryService service;
    public AuditController(AuditQueryService service) { this.service = service; }
    @GetMapping
    public ApiResponse<PageResponse<AuditLogResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.list(page, size), "Audit logs retrieved", requestId);
    }
}
