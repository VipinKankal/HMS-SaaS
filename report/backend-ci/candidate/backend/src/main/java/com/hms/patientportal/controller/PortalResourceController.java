package com.hms.modules.patientportal.controller;

import org.springframework.web.bind.annotation.*;
import java.util.Map;

import com.hms.common.response.ApiResponse;
import com.hms.common.response.PageResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.patientportal.service.PatientPortalAuthService;
import com.hms.modules.patientportal.service.PortalResourceService;
@io.swagger.v3.oas.annotations.tags.Tag(name = "Patient Portal")
@RestController
@RequestMapping("/api/v1/portal")
public class PortalResourceController {
    private final PatientPortalAuthService auth;
    private final PortalResourceService resources;
    public PortalResourceController(PatientPortalAuthService auth, PortalResourceService resources) {
        this.auth = auth; this.resources = resources;
    }
    @io.swagger.v3.oas.annotations.Operation(summary = "list Portal Resource", description = "list Portal Resource. Uses an opaque patient portal session token, not a staff JWT.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping({"/lab-reports", "/radiology-reports", "/dicom", "/discharges", "/payments", "/receipts", "/notifications"})
    public ApiResponse<PageResponse<Map<String, Object>>> list(
            jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        String path = request.getRequestURI();
        String name = path.substring(path.lastIndexOf('/') + 1).replace('-', '_').toUpperCase(java.util.Locale.ROOT);
        return ApiResponse.success(resources.list(auth.requireSession(authorization),
                PortalResourceService.Resource.valueOf(name), page, size), "Resources retrieved", requestId);
    }
}
