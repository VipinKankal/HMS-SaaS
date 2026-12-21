package com.hms.modules.ipdpackage.service;

import com.hms.common.exception.*;
import com.hms.common.response.PageResponse;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.catalog.MasterRecordStatus;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
public class IpdPackageService {
        private final IpdPackageRepository packages;
        private final IpdPackageVersionRepository versions;
        private final IpdPackageVersionServiceRepository services;
        private final DepartmentRepository departments;
        private final LabTestMasterRepository labs;
        private final RadiologyProcedureRepository radiology;
        private final IpdPackageCategoryRepository packageCategories;
        private final AuthorizationService auth;
        private final AuditService audit;
        private final ServiceCodeService serviceCodes;
        private final JdbcTemplate jdbc;

        public IpdPackageService(IpdPackageRepository p, IpdPackageVersionRepository v,
                        IpdPackageVersionServiceRepository s,
                        DepartmentRepository d, LabTestMasterRepository l, RadiologyProcedureRepository r,
                        IpdPackageCategoryRepository packageCategories,
                        AuthorizationService a, AuditService audit, ServiceCodeService serviceCodes,
                        JdbcTemplate jdbc) {
                packages = p;
                versions = v;
                services = s;
                departments = d;
                labs = l;
                radiology = r;
                this.packageCategories = packageCategories;
                auth = a;
                this.audit = audit;
                this.serviceCodes = serviceCodes;
                this.jdbc = jdbc;
        }

        @Transactional(readOnly = true)
        public PageResponse<IpdPackageResponse> list(String status, int page, int size) {
                auth.requireAnyRole("HOSPITAL_ADMIN", "RECEPTIONIST");
                var result = packages.searchByStatus(auth.requireOrganizationId(), auth.requireBranchId(),
                                normalizeFilter(status),
                                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
                return PageResponse.from(result, p -> map(p, versions
                                .findByPackageIdAndVersionNumber(p.getId(), p.getCurrentVersion()).orElseThrow()));
        }

        @Transactional(readOnly = true)
        public PageResponse<IpdPackageResponse> list(int page, int size) {
                return list(null, page, size);
        }

        @Transactional(readOnly = true)
        public IpdPackageResponse get(UUID id) {
                IpdPackage p = require(id);
                return map(p, versions.findByPackageIdAndVersionNumber(id, p.getCurrentVersion()).orElseThrow());
        }

        @Transactional(readOnly = true)
        public List<IpdPackageResponse> history(UUID id) {
                IpdPackage p = require(id);
                return versions.findByPackageIdOrderByVersionNumberDesc(id).stream().map(v -> map(p, v)).toList();
        }

        @Transactional
        public IpdPackageResponse create(IpdPackageRequest request) {
                auth.requireRole("HOSPITAL_ADMIN");
                UUID org = auth.requireOrganizationId(), branch = auth.requireBranchId();
                String code = serviceCodes.next("IPD");
                validateDefinition(request);
                String status = normalizeStatus(request.status());
                if ("ACTIVE".equals(status) && (request.includedDays() == null || request.includedDays() < 1))
                        throw new BusinessValidationException("IPD_PACKAGE_INVALID",
                                        "Included days are required before activating this package");
                if (packages.existsByBranchIdAndCodeIgnoreCase(branch, code))
                        throw new ConflictException("IPD_PACKAGE_CODE_CONFLICT",
                                        "Package code already exists in this branch");
                validateDepartment(request.departmentId(), org, branch);
                IpdPackageCategory category = requireActiveCategory(request.category(), org, branch);
                Instant now = Instant.now();
                IpdPackage p = new IpdPackage();
                p.setOrganizationId(org);
                p.setBranchId(branch);
                p.setCode(code);
                p.setCatalogStatus(status);
                p.setCurrentVersion(1);
                p.setCreatedBy(auth.currentUserId());
                p.setCreatedAt(now);
                p.setUpdatedAt(now);
                p = packages.save(p);
                IpdPackageVersion v = writeVersion(p, request, 1, category);
                audit.record(AuditService.AuditEntry.of("IPD_PACKAGE", "IPD_PACKAGE_CREATED", "IpdPackage", p.getId())
                                .withOrganization(org).withSnapshot(null,
                                                Map.of("code", code, "version", 1, "status", p.getCatalogStatus())));
                return map(p, v);
        }

        @Transactional
        public IpdPackageResponse newVersion(UUID id, IpdPackageRequest request) {
                auth.requireRole("HOSPITAL_ADMIN");
                IpdPackage p = require(id);
                if (p.getDeletedAt() != null)
                        throw new ConflictException("IPD_PACKAGE_ARCHIVED", "Archived packages cannot be edited");
                if (request.code() != null && !p.getCode().equalsIgnoreCase(request.code()))
                        throw new ConflictException("IPD_PACKAGE_CODE_IMMUTABLE", "Package code cannot be changed");
                validateDefinition(request);
                if ("ACTIVE".equals(p.getCatalogStatus()) && request.includedDays() == null)
                        throw new BusinessValidationException("IPD_PACKAGE_INVALID",
                                        "Included days are required before updating an active package");
                validateDepartment(request.departmentId(), p.getOrganizationId(), p.getBranchId());
                IpdPackageCategory category = requireActiveCategory(request.category(), p.getOrganizationId(),
                                p.getBranchId());
                int n = p.getCurrentVersion() + 1;
                IpdPackageVersion v = writeVersion(p, request, n, category);
                p.setCurrentVersion(n);
                p.setUpdatedAt(Instant.now());
                p = packages.save(p);
                audit.record(AuditService.AuditEntry.of("IPD_PACKAGE", "IPD_PACKAGE_VERSION_CREATED", "IpdPackage", id)
                                .withSnapshot(Map.of("version", n - 1), Map.of("version", n)));
                return map(p, v);
        }

        @Transactional
        public IpdPackageResponse status(UUID id, String status, String reason) {
                auth.requireRole("HOSPITAL_ADMIN");
                String normalizedReason = requireReason(reason);
                IpdPackage p = packages.findForUpdate(id, auth.requireOrganizationId(), auth.requireBranchId())
                                .orElseThrow(() -> new ResourceNotFoundException("IPD_PACKAGE_NOT_FOUND",
                                                "IPD package not found"));
                String normalized = normalizeRequestedStatus(status);
                String old = MasterRecordStatus.effective(p.getCatalogStatus(), p.getDeletedAt());
                if (old.equals(normalized))
                        throw new ConflictException("IPD_PACKAGE_STATUS_UNCHANGED",
                                        "Package is already in the requested status");
                if ("ACTIVE".equals(normalized)) {
                        IpdPackageVersion v = versions.findByPackageIdAndVersionNumber(id, p.getCurrentVersion())
                                        .orElseThrow();
                        if (v.getName() == null || v.getIncludedDays() == null || v.getIncludedDays() < 1)
                                throw new BusinessValidationException("IPD_PACKAGE_INVALID",
                                                "Package definition is incomplete");
                        if (v.getPackageCategoryId() == null || packageCategories.findForUpdate(
                                        v.getPackageCategoryId(), p.getOrganizationId(), p.getBranchId())
                                        .filter(category -> "ACTIVE".equals(category.getStatus())
                                                        && category.getDeletedAt() == null)
                                        .isEmpty())
                                throw new BusinessValidationException("IPD_PACKAGE_CATEGORY_INVALID",
                                                "The package category must be active before reactivating this package");
                }
                Instant now = Instant.now();
                p.setCatalogStatus(MasterRecordStatus.stored(normalized));
                p.setDeletedAt("ARCHIVED".equals(normalized) ? now : null);
                p.setUpdatedAt(now);
                p = packages.save(p);
                String action = "ACTIVE".equals(normalized) ? "IPD_PACKAGE_ACTIVATED"
                                : "INACTIVE".equals(normalized) ? "IPD_PACKAGE_DEACTIVATED"
                                                : "IPD_PACKAGE_STATUS_CHANGED";
                audit.record(AuditService.AuditEntry.of("IPD_PACKAGE", action, "IpdPackage", id).withSnapshot(
                                Map.of("status", old), Map.of("status", normalized, "reason", normalizedReason)));
                return map(p, versions.findByPackageIdAndVersionNumber(id, p.getCurrentVersion()).orElseThrow());
        }

        @Transactional
        public IpdPackageResponse duplicate(UUID id, String name, String code) {
                if (name == null || name.trim().length() < 3 || name.trim().length() > 150)
                        throw new BusinessValidationException("IPD_PACKAGE_DUPLICATE_INVALID",
                                        "A valid new package name is required");
                IpdPackage source = require(id);
                IpdPackageVersion current = versions.findByPackageIdAndVersionNumber(id, source.getCurrentVersion())
                                .orElseThrow();
                IpdPackageCategory category = packageCategories
                                .findByIdAndOrganizationIdAndBranchIdAndDeletedAtIsNull(current.getPackageCategoryId(),
                                                source.getOrganizationId(), source.getBranchId())
                                .filter(c -> "ACTIVE".equals(c.getStatus()))
                                .orElseThrow(() -> new BusinessValidationException("IPD_PACKAGE_CATEGORY_INVALID",
                                                "The package category must be active before duplicating this package"));
                IpdPackageRequest copy = requestFrom(current, services.findByPackageVersionId(current.getId()), name,
                                null, category.getName());
                IpdPackageResponse created = create(copy);
                audit.record(AuditService.AuditEntry.of("IPD_PACKAGE", "IPD_PACKAGE_DUPLICATED", "IpdPackage",
                                created.id()));
                return get(created.id());
        }

        @Transactional
        public IpdPackageResponse delete(UUID id, String reason) {
                return status(id, "ARCHIVED", reason);
        }

        @Transactional
        public void hardDelete(UUID id) {
                auth.requireRole("HOSPITAL_ADMIN");
                UUID organizationId = auth.requireOrganizationId(), branchId = auth.requireBranchId();
                IpdPackage p = packages.findForUpdate(id, organizationId, branchId)
                                .orElseThrow(() -> new ResourceNotFoundException("IPD_PACKAGE_NOT_FOUND",
                                                "IPD package not found"));
                if (!"ARCHIVED".equals(MasterRecordStatus.effective(p.getCatalogStatus(), p.getDeletedAt())))
                        throw new ConflictException("IPD_PACKAGE_HARD_DELETE_ARCHIVED_ONLY",
                                        "Only archived IPD packages can be permanently deleted");
                Boolean hasReferences = jdbc.queryForObject(
                                """
                                                select exists(select 1 from service_price_versions where service_kind='IPD_PACKAGE' and service_id=?)
                                                 or exists(select 1 from ipd_price_operation_rows where kind='IPD_PACKAGE' and service_id=?)
                                                 or exists(select 1 from service_price_versions spv join ipd_package_versions v on v.id=spv.ipd_definition_version_id where v.package_id=?)
                                                 or exists(select 1 from ipd_price_operation_rows r join ipd_package_versions v on v.id=r.definition_version_id where v.package_id=?)
                                                 or exists(select 1 from ipd_package_coverage_versions where package_id=?)
                                                 or exists(select 1 from ipd_package_clinical_confirmations where package_id=?)
                                                 or exists(select 1 from ipd_package_activations where package_id=?)
                                                 or exists(select 1 from ipd_package_adjustment_requests where replacement_package_id=?)
                                                """,
                                Boolean.class, id, id, id, id, id, id, id, id);
                if (Boolean.TRUE.equals(hasReferences))
                        throw new ConflictException("IPD_PACKAGE_HARD_DELETE_HAS_DEPENDENCIES",
                                        "Pricing or clinical history references this package");
                List<IpdPackageVersion> packageVersions = versions.findByPackageIdOrderByVersionNumberDesc(id);
                for (IpdPackageVersion version : packageVersions)
                        services.deleteAll(services.findByPackageVersionId(version.getId()));
                versions.deleteAll(packageVersions);
                audit.record(AuditService.AuditEntry.of("IPD_PACKAGE", "IPD_PACKAGE_HARD_DELETED", "IpdPackage", id)
                                .withOrganization(organizationId)
                                .withSnapshot(Map.of("code", p.getCode(), "versionCount", packageVersions.size()),
                                                Map.of("permanentDeletion", true)));
                packages.delete(p);
                packages.flush();
        }

        private IpdPackageVersion writeVersion(IpdPackage p, IpdPackageRequest r, int number,
                        IpdPackageCategory category) {
                IpdPackageVersion v = new IpdPackageVersion();
                v.setPackageId(p.getId());
                v.setVersionNumber(number);
                v.setName(r.name().trim());
                v.setCategory(r.category().trim().toUpperCase(Locale.ROOT));
                v.setPackageCategoryId(category.getId());
                v.setDepartmentId(r.departmentId());
                v.setDescription(r.description().trim());
                v.setRoomCategory(trimToNull(r.roomCategory()));
                v.setBedCategory(r.bedCategory());
                v.setIncludedDays(r.includedDays());
                v.setCoverageStartRule(trimToNull(r.coverageStartRule()));
                v.setCreatedBy(auth.currentUserId());
                v.setCreatedAt(Instant.now());
                v = versions.save(v);
                Set<String> unique = new HashSet<>();
                for (var item : includedServices(r)) {
                        String type = item.serviceType().trim().toUpperCase(Locale.ROOT);
                        String key = type + ":" + item.serviceId();
                        if (!unique.add(key))
                                throw new BusinessValidationException("IPD_PACKAGE_DUPLICATE_SERVICE",
                                                "Duplicate included service");
                        var resolved = resolveService(type, item.serviceId(), p.getOrganizationId(), p.getBranchId());
                        var s = new IpdPackageVersionService();
                        s.setPackageVersionId(v.getId());
                        s.setServiceType(type);
                        s.setServiceId(item.serviceId());
                        s.setServiceName(resolved[0]);
                        s.setServiceActive(Boolean.parseBoolean(resolved[1]));
                        s.setQuantity(item.quantity());
                        s.setCoverageNotes(item.coverageNotes());
                        services.save(s);
                }
                return v;
        }

        private void validateDefinition(IpdPackageRequest r) {
                if (r.includedDays() != null && r.includedDays() < 1)
                        throw new BusinessValidationException("IPD_PACKAGE_INVALID", "Included days must be positive");
                Set<String> unique = new HashSet<>();
                for (var item : includedServices(r)) {
                        if (item == null || item.serviceType() == null || item.serviceId() == null
                                        || item.quantity() == null || item.quantity() < 1)
                                throw new BusinessValidationException("IPD_PACKAGE_SERVICE_INVALID",
                                                "Included service type, ID and positive quantity are required");
                        if (!unique.add(item.serviceType().trim().toUpperCase(Locale.ROOT) + ":" + item.serviceId()))
                                throw new BusinessValidationException("IPD_PACKAGE_DUPLICATE_SERVICE",
                                                "Duplicate included service");
                }
        }

        private List<IpdPackageRequest.IncludedService> includedServices(IpdPackageRequest request) {
                return request.includedServices() == null ? List.of() : request.includedServices();
        }

        private String trimToNull(String value) {
                return value == null || value.isBlank() ? null : value.trim();
        }

        private String[] resolveService(String type, UUID id, UUID org, UUID branch) {
                if ("LAB".equals(type)) {
                        var x = labs.findById(id).filter(a -> org.equals(a.getOrganizationId())
                                        && (a.getBranchId() == null || branch.equals(a.getBranchId()))
                                        && a.getDeletedAt() == null && "ACTIVE".equalsIgnoreCase(a.getStatus()))
                                        .orElseThrow(() -> new BusinessValidationException(
                                                        "IPD_PACKAGE_SERVICE_INVALID",
                                                        "Select an active lab service available to this branch"));
                        return new String[] { x.getName(), "true" };
                }
                if ("RADIOLOGY".equals(type)) {
                        var x = radiology.findById(id).filter(a -> org.equals(a.getOrganizationId())
                                        && (a.getBranchId() == null || branch.equals(a.getBranchId()))
                                        && a.getDeletedAt() == null && "ACTIVE".equalsIgnoreCase(a.getStatus()))
                                        .orElseThrow(() -> new BusinessValidationException(
                                                        "IPD_PACKAGE_SERVICE_INVALID",
                                                        "Select an active radiology service available to this branch"));
                        return new String[] { x.getName(), "true" };
                }
                throw new BusinessValidationException("IPD_PACKAGE_SERVICE_TYPE_UNSUPPORTED",
                                "Only existing LAB and RADIOLOGY catalogs are currently supported");
        }

        private IpdPackageResponse map(IpdPackage p, IpdPackageVersion v) {
                Department d = departments.findById(v.getDepartmentId()).orElse(null);
                return new IpdPackageResponse(p.getId(), p.getCode(),
                                MasterRecordStatus.effective(p.getCatalogStatus(), p.getDeletedAt()),
                                v.getVersionNumber(), "PRICING_REQUIRED", v.getName(), v.getCategory(),
                                v.getPackageCategoryId(), v.getDepartmentId(), d == null ? null : d.getName(),
                                v.getDescription(), v.getRoomCategory(), v.getBedCategory(), v.getIncludedDays(),
                                v.getCoverageStartRule(),
                                services.findByPackageVersionId(v.getId()).stream()
                                                .map(s -> new IpdPackageResponse.ServiceItem(s.getServiceType(),
                                                                s.getServiceId(), s.getServiceName(), s.getQuantity(),
                                                                s.getCoverageNotes(), s.getServiceActive()))
                                                .toList(),
                                p.getCreatedBy(), p.getCreatedAt(), p.getUpdatedAt());
        }

        private IpdPackage require(UUID id) {
                auth.requireRole("HOSPITAL_ADMIN");
                return packages.findByIdAndOrganizationIdAndBranchId(id, auth.requireOrganizationId(),
                                auth.requireBranchId())
                                .orElseThrow(() -> new ResourceNotFoundException("IPD_PACKAGE_NOT_FOUND",
                                                "IPD package not found"));
        }

        private void validateDepartment(UUID id, UUID org, UUID branch) {
                if (!departments.existsByIdAndOrganizationIdAndBranchId(id, org, branch))
                        throw new BusinessValidationException("IPD_PACKAGE_DEPARTMENT_INVALID",
                                        "Department must belong to the current branch");
        }

        private IpdPackageCategory requireActiveCategory(String name, UUID org, UUID branch) {
                return packageCategories.findActiveForUpdate(org, branch, name.trim())
                                .orElseThrow(() -> new BusinessValidationException("IPD_PACKAGE_CATEGORY_INVALID",
                                                "Select an active IPD package category from this branch"));
        }

        private String normalizeStatus(String s) {
                String n = s == null || s.isBlank() ? "DRAFT" : s.trim().toUpperCase(Locale.ROOT);
                if (!Set.of("DRAFT", "ACTIVE", "INACTIVE").contains(n))
                        throw new BusinessValidationException("IPD_PACKAGE_STATUS_INVALID",
                                        "Status must be DRAFT, ACTIVE or INACTIVE");
                return n;
        }

        private String normalizeRequestedStatus(String s) {
                String n = s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
                if (!Set.of("ACTIVE", "INACTIVE", "ARCHIVED").contains(n))
                        throw new BusinessValidationException("IPD_PACKAGE_STATUS_INVALID",
                                        "Status must be ACTIVE, INACTIVE or ARCHIVED");
                return n;
        }

        private String normalizeFilter(String s) {
                String n = s == null || s.isBlank() ? "ACTIVE" : s.trim().toUpperCase(Locale.ROOT);
                if (!Set.of("ACTIVE", "INACTIVE", "ARCHIVED", "DRAFT", "ALL").contains(n))
                        throw new BusinessValidationException("IPD_PACKAGE_STATUS_FILTER_INVALID",
                                        "Status filter must be ACTIVE, INACTIVE, ARCHIVED, DRAFT or ALL");
                return n;
        }

        private String requireReason(String reason) {
                if (reason == null || reason.isBlank() || reason.trim().length() > 500)
                        throw new BusinessValidationException("REASON_REQUIRED",
                                        "A reason of 1 to 500 characters is required");
                return reason.trim();
        }

        private IpdPackageRequest requestFrom(IpdPackageVersion v, List<IpdPackageVersionService> entries, String name,
                        String code, String categoryName) {
                return new IpdPackageRequest(name, code, categoryName, v.getDepartmentId(), v.getDescription(),
                                v.getRoomCategory(), v.getBedCategory(), v.getIncludedDays(), v.getCoverageStartRule(),
                                entries.stream().map(s -> new IpdPackageRequest.IncludedService(s.getServiceType(),
                                                s.getServiceId(), s.getQuantity(), s.getCoverageNotes())).toList(),
                                "DRAFT");
        }
}
