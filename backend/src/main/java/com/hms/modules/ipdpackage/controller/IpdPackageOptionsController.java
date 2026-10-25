package com.hms.modules.ipdpackage.controller;
import com.hms.common.response.ApiResponse;import com.hms.common.web.RequestIdFilter;import com.hms.security.AuthorizationService;
import com.hms.modules.master.repository.DepartmentRepository;import com.hms.modules.laboratory.repository.LabTestMasterRepository;import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import org.springframework.web.bind.annotation.*;import java.util.*;
@io.swagger.v3.oas.annotations.tags.Tag(name = "ipdpackage")
@RestController @RequestMapping("/api/v1/hospital-admin/ipd-package-options")
public class IpdPackageOptionsController {
 private final AuthorizationService auth;private final DepartmentRepository departments;private final LabTestMasterRepository labs;private final RadiologyProcedureRepository radiology;
 public IpdPackageOptionsController(AuthorizationService a,DepartmentRepository d,LabTestMasterRepository l,RadiologyProcedureRepository r){auth=a;departments=d;labs=l;radiology=r;}
    @io.swagger.v3.oas.annotations.Operation(summary = "options Ipd Package Options", description = "options Ipd Package Options. Service authorization checks include HOSPITAL_ADMIN. Checks may depend on request data and tenant scope.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Successful response")
    @GetMapping public ApiResponse<Map<String,Object>> options(@RequestParam(defaultValue="")String search,@RequestAttribute(name=RequestIdFilter.REQUEST_ATTRIBUTE,required=false)String rid){auth.requireRole("HOSPITAL_ADMIN");UUID org=auth.requireOrganizationId(),branch=auth.requireBranchId();Map<String,Object> out=new LinkedHashMap<>();out.put("departments",departments.findByBranchIdAndStatus(branch,"ACTIVE"));String term=search.isBlank()?null:search.trim();out.put("laboratoryTests",labs.listForOwner(org,"ACTIVE",term));out.put("radiologyServices",radiology.listForOwner(org,"ACTIVE",term));return ApiResponse.success(out,"IPD package options retrieved",rid);}
}
