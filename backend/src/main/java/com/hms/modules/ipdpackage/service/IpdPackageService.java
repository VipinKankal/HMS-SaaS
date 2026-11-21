package com.hms.modules.ipdpackage.service;

import com.hms.common.exception.*;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.code.ServiceCodeService;
import com.hms.modules.ipdpackage.dto.*;
import com.hms.modules.ipdpackage.entity.*;
import com.hms.modules.ipdpackage.repository.*;
import com.hms.modules.master.entity.Department;
import com.hms.modules.master.repository.DepartmentRepository;
import com.hms.modules.laboratory.repository.LabTestMasterRepository;
import com.hms.modules.radiology.repository.RadiologyProcedureRepository;
import com.hms.security.AuthorizationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
public class IpdPackageService {
 private final IpdPackageRepository packages; private final IpdPackageVersionRepository versions;
 private final IpdPackageVersionServiceRepository services; private final DepartmentRepository departments;
 private final LabTestMasterRepository labs; private final RadiologyProcedureRepository radiology;
 private final IpdPackageCategoryRepository packageCategories;
 private final AuthorizationService auth; private final AuditService audit;
 private final ServiceCodeService serviceCodes;
 public IpdPackageService(IpdPackageRepository p,IpdPackageVersionRepository v,IpdPackageVersionServiceRepository s,
  DepartmentRepository d,LabTestMasterRepository l,RadiologyProcedureRepository r,IpdPackageCategoryRepository packageCategories,
  AuthorizationService a,AuditService audit,ServiceCodeService serviceCodes){
  packages=p;versions=v;services=s;departments=d;labs=l;radiology=r;this.packageCategories=packageCategories;auth=a;this.audit=audit;this.serviceCodes=serviceCodes;
 }
 @Transactional(readOnly=true) public PageResponse<IpdPackageResponse> list(int page,int size){
  auth.requireRole("HOSPITAL_ADMIN"); var result=packages.findByOrganizationIdAndBranchId(auth.requireOrganizationId(),auth.requireBranchId(),PageRequest.of(Math.max(0,page),Math.min(100,Math.max(1,size))));
  return PageResponse.from(result,p->map(p,versions.findByPackageIdAndVersionNumber(p.getId(),p.getCurrentVersion()).orElseThrow()));
 }
 @Transactional(readOnly=true) public IpdPackageResponse get(UUID id){IpdPackage p=require(id); return map(p,versions.findByPackageIdAndVersionNumber(id,p.getCurrentVersion()).orElseThrow());}
 @Transactional(readOnly=true) public List<IpdPackageResponse> history(UUID id){IpdPackage p=require(id);return versions.findByPackageIdOrderByVersionNumberDesc(id).stream().map(v->map(p,v)).toList();}
 @Transactional public IpdPackageResponse create(IpdPackageRequest request){
  auth.requireRole("HOSPITAL_ADMIN"); UUID org=auth.requireOrganizationId(),branch=auth.requireBranchId(); String code=serviceCodes.next("IPD");
  validateDefinition(request);
  if(packages.existsByBranchIdAndCodeIgnoreCase(branch,code))throw new ConflictException("IPD_PACKAGE_CODE_CONFLICT","Package code already exists in this branch");
  validateDepartment(request.departmentId(),org,branch); IpdPackageCategory category=requireActiveCategory(request.category(),org,branch); Instant now=Instant.now(); IpdPackage p=new IpdPackage();p.setOrganizationId(org);p.setBranchId(branch);p.setCode(code);p.setCatalogStatus(normalizeStatus(request.status()));p.setCurrentVersion(1);p.setCreatedBy(auth.currentUserId());p.setCreatedAt(now);p.setUpdatedAt(now);p=packages.save(p);
  IpdPackageVersion v=writeVersion(p,request,1,category); audit.record(AuditService.AuditEntry.of("IPD_PACKAGE","IPD_PACKAGE_CREATED","IpdPackage",p.getId()).withOrganization(org).withSnapshot(null,Map.of("code",code,"version",1,"status",p.getCatalogStatus())));return map(p,v);
 }
 @Transactional public IpdPackageResponse newVersion(UUID id,IpdPackageRequest request){
  auth.requireRole("HOSPITAL_ADMIN");
  IpdPackage p=require(id); if(request.code()!=null && !p.getCode().equalsIgnoreCase(request.code()))throw new ConflictException("IPD_PACKAGE_CODE_IMMUTABLE","Package code cannot be changed"); validateDefinition(request);validateDepartment(request.departmentId(),p.getOrganizationId(),p.getBranchId());IpdPackageCategory category=requireActiveCategory(request.category(),p.getOrganizationId(),p.getBranchId());int n=p.getCurrentVersion()+1;IpdPackageVersion v=writeVersion(p,request,n,category);p.setCurrentVersion(n);p.setUpdatedAt(Instant.now());p=packages.save(p);
  audit.record(AuditService.AuditEntry.of("IPD_PACKAGE","IPD_PACKAGE_VERSION_CREATED","IpdPackage",id).withSnapshot(Map.of("version",n-1),Map.of("version",n)));return map(p,v);
 }
 @Transactional public IpdPackageResponse status(UUID id,String status){
  auth.requireRole("HOSPITAL_ADMIN");
  IpdPackage p=require(id);String normalized=normalizeStatus(status);if("ACTIVE".equals(normalized)){IpdPackageVersion v=versions.findByPackageIdAndVersionNumber(id,p.getCurrentVersion()).orElseThrow();if(v.getName()==null||v.getIncludedDays()==null||v.getIncludedDays()<1)throw new BusinessValidationException("IPD_PACKAGE_INVALID","Package definition is incomplete");}
  String old=p.getCatalogStatus();p.setCatalogStatus(normalized);p.setUpdatedAt(Instant.now());p=packages.save(p);String action="ACTIVE".equals(normalized)?"IPD_PACKAGE_ACTIVATED":"INACTIVE".equals(normalized)?"IPD_PACKAGE_DEACTIVATED":"IPD_PACKAGE_STATUS_CHANGED";
  audit.record(AuditService.AuditEntry.of("IPD_PACKAGE",action,"IpdPackage",id).withSnapshot(Map.of("status",old),Map.of("status",normalized)));return get(id);
 }
 @Transactional public IpdPackageResponse duplicate(UUID id,String name,String code){if(name==null||name.trim().length()<3||name.trim().length()>150)throw new BusinessValidationException("IPD_PACKAGE_DUPLICATE_INVALID","A valid new package name is required");IpdPackage source=require(id);IpdPackageVersion current=versions.findByPackageIdAndVersionNumber(id,source.getCurrentVersion()).orElseThrow();IpdPackageCategory category=packageCategories.findByIdAndOrganizationIdAndBranchIdAndDeletedAtIsNull(current.getPackageCategoryId(),source.getOrganizationId(),source.getBranchId()).filter(c->"ACTIVE".equals(c.getStatus())).orElseThrow(()->new BusinessValidationException("IPD_PACKAGE_CATEGORY_INVALID","The package category must be active before duplicating this package"));
  IpdPackageRequest copy=requestFrom(current,services.findByPackageVersionId(current.getId()),name,null,category.getName());IpdPackageResponse created=create(copy);audit.record(AuditService.AuditEntry.of("IPD_PACKAGE","IPD_PACKAGE_DUPLICATED","IpdPackage",created.id()));return get(created.id());}
 @Transactional public IpdPackageResponse delete(UUID id){
  auth.requireRole("HOSPITAL_ADMIN");
  IpdPackage p=require(id);
  p.setCatalogStatus("INACTIVE");p.setDeletedAt(Instant.now());p.setUpdatedAt(Instant.now());
  p=packages.save(p);
  audit.record(AuditService.AuditEntry.of("IPD_PACKAGE","IPD_PACKAGE_DELETED","IpdPackage",id));
  return map(p,versions.findByPackageIdAndVersionNumber(id,p.getCurrentVersion()).orElseThrow());
 }
 private IpdPackageVersion writeVersion(IpdPackage p,IpdPackageRequest r,int number,IpdPackageCategory category){
  IpdPackageVersion v=new IpdPackageVersion();v.setPackageId(p.getId());v.setVersionNumber(number);v.setName(r.name().trim());v.setCategory(r.category().trim().toUpperCase(Locale.ROOT));v.setPackageCategoryId(category.getId());v.setDepartmentId(r.departmentId());v.setDescription(r.description().trim());v.setRoomCategory(r.roomCategory().trim());v.setBedCategory(r.bedCategory());v.setIncludedDays(r.includedDays());v.setCoverageStartRule(r.coverageStartRule().trim());v.setAccommodationNotes(r.accommodationNotes());v.setClinicalEligibilityNotes(r.clinicalEligibilityNotes());v.setExclusions(r.exclusions()==null?"":r.exclusions());v.setAdditionalChargesNotes(r.additionalChargesNotes());v.setInternalNotes(r.internalNotes());v.setCreatedBy(auth.currentUserId());v.setCreatedAt(Instant.now());v=versions.save(v);
  Set<String> unique=new HashSet<>();for(var item:r.includedServices()){String type=item.serviceType().trim().toUpperCase(Locale.ROOT);String key=type+":"+item.serviceId();if(!unique.add(key))throw new BusinessValidationException("IPD_PACKAGE_DUPLICATE_SERVICE","Duplicate included service");var resolved=resolveService(type,item.serviceId(),p.getOrganizationId(),p.getBranchId());var s=new IpdPackageVersionService();s.setPackageVersionId(v.getId());s.setServiceType(type);s.setServiceId(item.serviceId());s.setServiceName(resolved[0]);s.setServiceActive(Boolean.parseBoolean(resolved[1]));s.setQuantity(item.quantity());s.setCoverageNotes(item.coverageNotes());services.save(s);}return v;
 }
 private void validateDefinition(IpdPackageRequest r){if(r.includedServices()==null||r.includedServices().isEmpty())throw new BusinessValidationException("IPD_PACKAGE_SERVICES_REQUIRED","At least one included service is required");Set<String> unique=new HashSet<>();for(var item:r.includedServices()){if(item.serviceType()==null||item.serviceId()==null||item.quantity()==null||item.quantity()<1)throw new BusinessValidationException("IPD_PACKAGE_SERVICE_INVALID","Included service type, ID and positive quantity are required");if(!unique.add(item.serviceType().trim().toUpperCase(Locale.ROOT)+":"+item.serviceId()))throw new BusinessValidationException("IPD_PACKAGE_DUPLICATE_SERVICE","Duplicate included service");}}
 private String[] resolveService(String type,UUID id,UUID org,UUID branch){if("LAB".equals(type)){var x=labs.findById(id).filter(a->org.equals(a.getOrganizationId())&&(a.getBranchId()==null||branch.equals(a.getBranchId()))&&a.getDeletedAt()==null).orElseThrow(()->new BusinessValidationException("IPD_PACKAGE_SERVICE_INVALID","Lab service is not available to this branch"));return new String[]{x.getName(),"ACTIVE".equalsIgnoreCase(x.getStatus())?"true":"false"};}
  if("RADIOLOGY".equals(type)){var x=radiology.findById(id).filter(a->org.equals(a.getOrganizationId())&&(a.getBranchId()==null||branch.equals(a.getBranchId()))&&a.getDeletedAt()==null).orElseThrow(()->new BusinessValidationException("IPD_PACKAGE_SERVICE_INVALID","Radiology service is not available to this branch"));return new String[]{x.getName(),"ACTIVE".equalsIgnoreCase(x.getStatus())?"true":"false"};}
  throw new BusinessValidationException("IPD_PACKAGE_SERVICE_TYPE_UNSUPPORTED","Only existing LAB and RADIOLOGY catalogs are currently supported");}
 private IpdPackageResponse map(IpdPackage p,IpdPackageVersion v){Department d=departments.findById(v.getDepartmentId()).orElse(null);return new IpdPackageResponse(p.getId(),p.getCode(),p.getCatalogStatus(),v.getVersionNumber(),"PRICING_REQUIRED",v.getName(),v.getCategory(),v.getPackageCategoryId(),v.getDepartmentId(),d==null?null:d.getName(),v.getDescription(),v.getRoomCategory(),v.getBedCategory(),v.getIncludedDays(),v.getCoverageStartRule(),v.getAccommodationNotes(),v.getClinicalEligibilityNotes(),v.getExclusions(),v.getAdditionalChargesNotes(),v.getInternalNotes(),services.findByPackageVersionId(v.getId()).stream().map(s->new IpdPackageResponse.ServiceItem(s.getServiceType(),s.getServiceId(),s.getServiceName(),s.getQuantity(),s.getCoverageNotes(),s.getServiceActive())).toList(),p.getCreatedBy(),p.getCreatedAt(),p.getUpdatedAt());}
 private IpdPackage require(UUID id){auth.requireRole("HOSPITAL_ADMIN");return packages.findByIdAndOrganizationIdAndBranchId(id,auth.requireOrganizationId(),auth.requireBranchId()).filter(p->p.getDeletedAt()==null).orElseThrow(()->new ResourceNotFoundException("IPD_PACKAGE_NOT_FOUND","IPD package not found"));}
 private void validateDepartment(UUID id,UUID org,UUID branch){if(!departments.existsByIdAndOrganizationIdAndBranchId(id,org,branch))throw new BusinessValidationException("IPD_PACKAGE_DEPARTMENT_INVALID","Department must belong to the current branch");}
 private IpdPackageCategory requireActiveCategory(String name,UUID org,UUID branch){return packageCategories.findByOrganizationIdAndBranchIdAndNameIgnoreCaseAndStatusAndDeletedAtIsNull(org,branch,name.trim(),"ACTIVE").orElseThrow(()->new BusinessValidationException("IPD_PACKAGE_CATEGORY_INVALID","Select an active IPD package category from this branch"));}
 private String normalizeStatus(String s){String n=s==null||s.isBlank()?"DRAFT":s.trim().toUpperCase(Locale.ROOT);if(!Set.of("DRAFT","ACTIVE","INACTIVE").contains(n))throw new BusinessValidationException("IPD_PACKAGE_STATUS_INVALID","Status must be DRAFT, ACTIVE or INACTIVE");return n;}
 private IpdPackageRequest requestFrom(IpdPackageVersion v,List<IpdPackageVersionService> entries,String name,String code,String categoryName){return new IpdPackageRequest(name,code,categoryName,v.getDepartmentId(),v.getDescription(),v.getRoomCategory(),v.getBedCategory(),v.getIncludedDays(),v.getCoverageStartRule(),v.getAccommodationNotes(),v.getClinicalEligibilityNotes(),v.getExclusions(),v.getAdditionalChargesNotes(),v.getInternalNotes(),entries.stream().map(s->new IpdPackageRequest.IncludedService(s.getServiceType(),s.getServiceId(),s.getQuantity(),s.getCoverageNotes())).toList(),"DRAFT");}
}
