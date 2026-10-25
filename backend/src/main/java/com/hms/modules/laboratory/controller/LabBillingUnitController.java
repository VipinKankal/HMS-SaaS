package com.hms.modules.laboratory.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import com.hms.common.response.ApiResponse;
import com.hms.security.AuthorizationService;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Laboratory")
@RestController
@RequestMapping("/api/v1/lab-billing-units")
public class LabBillingUnitController {

    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    public LabBillingUnitController(JdbcTemplate jdbc, AuthorizationService auth) {
        this.jdbc = jdbc; this.auth = auth;
    }
    @GetMapping
    public Object list() {
        UUID org = auth.requireOrganizationId();
        auth.requireAnyRole("HOSPITAL_ADMIN","HOSPITAL_OWNER","DOCTOR","RECEPTIONIST","LAB_STAFF","LAB_TECHNICIAN");
        return ApiResponse.success(jdbc.queryForList(
            "select id, code, label, status from lab_billing_units where status='ACTIVE' order by label", org),
            "Laboratory billing units retrieved", null);
    }
}
