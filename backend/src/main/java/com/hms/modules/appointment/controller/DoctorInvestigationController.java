package com.hms.modules.appointment.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.appointment.service.DoctorInvestigationSearchService;
import com.hms.modules.clinical.dto.response.InvestigationSearchResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctor/investigations")
public class DoctorInvestigationController {

    private final DoctorInvestigationSearchService service;

    public DoctorInvestigationController(DoctorInvestigationSearchService service) {
        this.service = service;
    }

    @GetMapping("/search")
    public ApiResponse<InvestigationSearchResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String modality,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ApiResponse.success(service.search(q, modality, page, size),
                "Investigation catalog search completed", requestId);
    }
}
