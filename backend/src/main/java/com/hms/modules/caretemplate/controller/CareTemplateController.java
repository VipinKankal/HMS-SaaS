package com.hms.modules.caretemplate.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.caretemplate.dto.request.CareTemplateFavoriteRequest;
import com.hms.modules.caretemplate.dto.request.CareTemplateRequest;
import com.hms.modules.caretemplate.dto.response.CareTemplateResponse;
import com.hms.modules.caretemplate.service.CareTemplateService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctor/care-templates")
public class CareTemplateController {
    private final CareTemplateService service;

    public CareTemplateController(CareTemplateService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<CareTemplateResponse>> list(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.list(), "Care templates retrieved", requestId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CareTemplateResponse> create(
            @Valid @RequestBody CareTemplateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.create(request), "Care template created", requestId);
    }

    @PutMapping("/{id}")
    public ApiResponse<CareTemplateResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody CareTemplateRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.update(id, request), "Care template updated", requestId);
    }

    @PatchMapping("/{id}/favorite")
    public ApiResponse<CareTemplateResponse> setFavorite(
            @PathVariable UUID id,
            @Valid @RequestBody CareTemplateFavoriteRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.setFavorite(id, request.isFavorite()),
                "Care template favorite updated", requestId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
