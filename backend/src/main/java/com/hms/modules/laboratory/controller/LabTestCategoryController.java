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
@RequestMapping("/api/v1/lab-test-categories")
public class LabTestCategoryController {

    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    public LabTestCategoryController(JdbcTemplate jdbc, AuthorizationService auth) {
        this.jdbc = jdbc; this.auth = auth;
    }
    @GetMapping
    public Object list() {
        UUID org = auth.requireOrganizationId();
        auth.requireAnyRole("HOSPITAL_ADMIN","HOSPITAL_OWNER","DOCTOR","RECEPTIONIST","LAB_STAFF","LAB_TECHNICIAN");
        return ApiResponse.success(jdbc.queryForList(
            "select id, name, status, created_by, created_at from lab_test_categories where organization_id=? order by name", org),
            "Laboratory test categories retrieved", null);
    }
    @PostMapping
    public Object create(@RequestBody Map<String,Object> body) {
        auth.requireRole("HOSPITAL_ADMIN");
        UUID org = auth.requireOrganizationId();
        String name = (String) body.get("name");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Category name is required");
        jdbc.update("insert into lab_test_categories(id, organization_id, name, status, created_by) values(?,?,?,'ACTIVE',?)",
            UUID.randomUUID(), org, name, auth.currentUserId());
        return ApiResponse.success(null, "Category created", null);
    }
}
