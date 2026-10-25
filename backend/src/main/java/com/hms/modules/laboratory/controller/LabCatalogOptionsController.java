package com.hms.modules.laboratory.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/laboratory/catalog")
public class LabCatalogOptionsController {
    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    public LabCatalogOptionsController(JdbcTemplate jdbc,AuthorizationService auth){this.jdbc=jdbc;this.auth=auth;}
    @GetMapping("/options")
    public Object options(){
        UUID org=auth.requireOrganizationId();
        return ApiResponse.success(Map.of(
            "categories",jdbc.queryForList("select id,name from lab_test_categories where organization_id=? and status='ACTIVE' order by name",org),
            "billingUnits",jdbc.queryForList("select id,code,label from lab_billing_units where status='ACTIVE' order by label"),
            "sampleTypes",jdbc.queryForList("select id,name from sample_types where organization_id=? and status='ACTIVE' order by name",org)),"Laboratory catalog options",null);
    }
    @PostMapping("/categories")
    public Object createCategory(@RequestBody Map<String,String> body){
        auth.requireRole("HOSPITAL_ADMIN");auth.requireBranchId();UUID org=auth.requireOrganizationId();
        String name=body.get("name");if(name==null||name.trim().length()<2||name.trim().length()>100)
            throw new BusinessValidationException("LAB_CATEGORY_INVALID","Category name must be 2 to 100 characters");
        String normalized=name.trim();
        if(Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from lab_test_categories where organization_id=? and lower(name)=lower(?)",Integer.class,org,normalized)))
            throw new ConflictException("LAB_CATEGORY_EXISTS","Category already exists in this hospital");
        UUID id=UUID.randomUUID();jdbc.update("insert into lab_test_categories(id,organization_id,name,created_by) values(?,?,?,?)",id,org,normalized,auth.currentUserId());
        return ApiResponse.success(Map.of("id",id,"name",normalized),"Laboratory category created",null);
    }
}
