package com.hms.modules.laboratory.controller;

import com.hms.common.code.ServiceCodeService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthorizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lab-test-categories")
public class LabTestCategoryController {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";

    private final JdbcTemplate jdbc;
    private final AuthorizationService authorization;
    private final ServiceCodeService serviceCodes;
    private final AuditService auditService;

    public LabTestCategoryController(JdbcTemplate jdbc, AuthorizationService authorization,
                                     ServiceCodeService serviceCodes, AuditService auditService) {
        this.jdbc = jdbc;
        this.authorization = authorization;
        this.serviceCodes = serviceCodes;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<LabTestCategoryResponse>>> list(
            @org.springframework.web.bind.annotation.RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "DOCTOR", "RECEPTIONIST",
                "LABORATORY_STAFF");
        UUID organizationId = authorization.requireOrganizationId();
        String filter = normalizeFilter(status);
        List<LabTestCategoryResponse> categories = jdbc.query(
                "select id, code, name, description, status, deleted_at, created_at, updated_at "
                        + "from lab_test_categories where organization_id = ? and "
                        + "(? = 'ALL' or (? = 'ARCHIVED' and deleted_at is not null) "
                        + "or (? <> 'ARCHIVED' and deleted_at is null and status = ?)) order by name",
                (rs, row) -> new LabTestCategoryResponse(
                        rs.getObject("id", UUID.class),
                        rs.getString("code"),
                        rs.getString("name"),
                        rs.getString("description"),
                        effectiveStatus(rs.getString("status"), rs.getTimestamp("deleted_at")),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant()),
                organizationId, filter, filter, filter, filter);
        return ResponseEntity.ok(ApiResponse.success(categories, "Laboratory test categories retrieved", requestId));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LabTestCategoryResponse>> create(
            @Valid @RequestBody LabTestCategoryRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        String name = request.name().trim();
        if (existsByName(organizationId, name, null)) {
            throw new ConflictException("LAB_TEST_CATEGORY_EXISTS", "A category with this name already exists");
        }
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String code = serviceCodes.next("LC");
        String status = normalizeStatus(request.status());
        jdbc.update("insert into lab_test_categories(id, organization_id, code, name, description, status, "
                        + "created_by, created_at, updated_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, organizationId, code, name, trim(request.description()), status,
                authorization.currentUserId(), Timestamp.from(now), Timestamp.from(now));
        auditService.record(AuditService.AuditEntry.of("LABORATORY", "LAB_TEST_CATEGORY_CREATE",
                "LabTestCategory", id));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                new LabTestCategoryResponse(id, code, name, trim(request.description()), status, now, now),
                "Laboratory test category created", requestId));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<LabTestCategoryResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestCategoryRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        LabTestCategoryResponse existing = requireForUpdate(id, organizationId);
        if ("ARCHIVED".equals(existing.status()))
            throw new ConflictException("LAB_TEST_CATEGORY_ARCHIVED", "Archived categories cannot be edited");
        String name = request.name().trim();
        if (existsByName(organizationId, name, id)) {
            throw new ConflictException("LAB_TEST_CATEGORY_EXISTS", "A category with this name already exists");
        }
        String status = normalizeStatus(request.status());
        if (!existing.status().equals(status))
            throw new ConflictException("LAB_TEST_CATEGORY_STATUS_WORKFLOW_REQUIRED",
                    "Use the status workflow and provide a reason");
        Instant updatedAt = Instant.now();
        jdbc.update("update lab_test_categories set name = ?, description = ?, status = ?, updated_at = ? "
                        + "where id = ? and organization_id = ?",
                name, trim(request.description()), status, Timestamp.from(updatedAt), id, organizationId);
        auditService.record(AuditService.AuditEntry.of("LABORATORY", "LAB_TEST_CATEGORY_UPDATE",
                "LabTestCategory", id));
        return ResponseEntity.ok(ApiResponse.success(
                new LabTestCategoryResponse(id, existing.code(), name, trim(request.description()), status,
                        existing.createdAt(), updatedAt),
                "Laboratory test category updated", requestId));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<LabTestCategoryResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestCategoryStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        LabTestCategoryResponse existing = requireForUpdate(id, organizationId);
        String requestedStatus = normalizeRequestedStatus(request.status());
        if (existing.status().equals(requestedStatus))
            throw new ConflictException("LAB_TEST_CATEGORY_STATUS_UNCHANGED",
                    "Category is already in the requested status");
        String dependencyFilter = "ACTIVE".equals(existing.status())
                ? " and status = 'ACTIVE' and deleted_at is null"
                : "";
        if (!"ACTIVE".equals(requestedStatus)
                && Boolean.TRUE.equals(jdbc.queryForObject(
                        "select exists(select 1 from lab_test_masters "
                                + "where organization_id = ? and category_id = ?" + dependencyFilter + ")",
                        Boolean.class, organizationId, id))) {
            throw new ConflictException("LAB_TEST_CATEGORY_IN_USE",
                    "This category is referenced by laboratory tests. Reassign or deactivate them first.");
        }
        String status = "ARCHIVED".equals(requestedStatus) ? STATUS_INACTIVE : requestedStatus;
        Instant updatedAt = Instant.now();
        Timestamp deletedAt = "ARCHIVED".equals(requestedStatus) ? Timestamp.from(updatedAt) : null;
        jdbc.update("update lab_test_categories set status = ?, deleted_at = ?, updated_at = ? where id = ? and organization_id = ?",
                status, deletedAt, Timestamp.from(updatedAt), id, organizationId);
        auditService.record(AuditService.AuditEntry.of("LABORATORY", "LAB_TEST_CATEGORY_STATUS_CHANGED",
                "LabTestCategory", id).withSnapshot(java.util.Map.of("status", existing.status()),
                        java.util.Map.of("status", requestedStatus, "reason", request.reason().trim())));
        return ResponseEntity.ok(ApiResponse.success(
                new LabTestCategoryResponse(id, existing.code(), existing.name(), existing.description(), requestedStatus,
                        existing.createdAt(), updatedAt),
                "Laboratory test category status updated", requestId));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<LabTestCategoryResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody LabTestCategoryStatusRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        LabTestCategoryStatusRequest archive = new LabTestCategoryStatusRequest("ARCHIVED", request.reason());
        return changeStatus(id, archive, requestId);
    }

    @DeleteMapping("/{id}/permanent")
    @Transactional
    public ResponseEntity<Void> hardDelete(@PathVariable UUID id) {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        LabTestCategoryResponse category = requireForUpdate(id, organizationId);
        if (!"ARCHIVED".equals(category.status())) {
            throw new ConflictException(
                    "LAB_TEST_CATEGORY_HARD_DELETE_ARCHIVED_ONLY",
                    "Only archived laboratory categories can be permanently deleted");
        }
        Boolean hasTests = jdbc.queryForObject(
                "select exists(select 1 from lab_test_masters where category_id = ?)",
                Boolean.class, id);
        if (Boolean.TRUE.equals(hasTests)) {
            throw new ConflictException(
                    "LAB_TEST_CATEGORY_HARD_DELETE_HAS_DEPENDENCIES",
                    "Laboratory tests or history still reference this category");
        }
        auditService.record(AuditService.AuditEntry.of(
                "LABORATORY", "LAB_TEST_CATEGORY_HARD_DELETED", "LabTestCategory", id)
                .withSnapshot(java.util.Map.of("code", category.code(), "name", category.name()),
                        java.util.Map.of("permanentDeletion", true)));
        jdbc.update("delete from lab_test_categories where id = ? and organization_id = ?", id, organizationId);
        return ResponseEntity.noContent().build();
    }

    private LabTestCategoryResponse require(UUID id, UUID organizationId) {
        return jdbc.query("select id, code, name, description, status, deleted_at, created_at, updated_at "
                        + "from lab_test_categories where id = ? and organization_id = ?",
                (rs, row) -> new LabTestCategoryResponse(
                        rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
                        rs.getString("description"), effectiveStatus(rs.getString("status"), rs.getTimestamp("deleted_at")),
                        rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()),
                id, organizationId).stream().findFirst().orElseThrow(() ->
                new ResourceNotFoundException("LAB_TEST_CATEGORY_NOT_FOUND", "Laboratory test category not found"));
    }

    private LabTestCategoryResponse requireForUpdate(UUID id, UUID organizationId) {
        return jdbc.query("select id, code, name, description, status, deleted_at, created_at, updated_at "
                        + "from lab_test_categories where id = ? and organization_id = ? for update",
                (rs, row) -> new LabTestCategoryResponse(
                        rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
                        rs.getString("description"), effectiveStatus(rs.getString("status"), rs.getTimestamp("deleted_at")),
                        rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()),
                id, organizationId).stream().findFirst().orElseThrow(() ->
                new ResourceNotFoundException("LAB_TEST_CATEGORY_NOT_FOUND", "Laboratory test category not found"));
    }

    private boolean existsByName(UUID organizationId, String name, UUID excludedId) {
        Boolean exists = excludedId == null
                ? jdbc.queryForObject("select exists(select 1 from lab_test_categories "
                        + "where organization_id = ? and deleted_at is null and lower(name) = lower(?))",
                Boolean.class, organizationId, name)
                : jdbc.queryForObject("select exists(select 1 from lab_test_categories "
                        + "where organization_id = ? and deleted_at is null and lower(name) = lower(?) and id <> ?)",
                Boolean.class, organizationId, name, excludedId);
        return Boolean.TRUE.equals(exists);
    }

    private static String normalizeStatus(String status) {
        String normalized = status == null || status.isBlank() ? STATUS_ACTIVE : status.trim().toUpperCase(Locale.ROOT);
        if (!STATUS_ACTIVE.equals(normalized) && !STATUS_INACTIVE.equals(normalized)) {
            throw new BusinessValidationException("LAB_TEST_CATEGORY_STATUS_INVALID",
                    "Laboratory test category status must be ACTIVE or INACTIVE");
        }
        return normalized;
    }

    private static String normalizeRequestedStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of(STATUS_ACTIVE, STATUS_INACTIVE, "ARCHIVED").contains(normalized)) {
            throw new BusinessValidationException("LAB_TEST_CATEGORY_STATUS_INVALID",
                    "Laboratory test category status must be ACTIVE, INACTIVE or ARCHIVED");
        }
        return normalized;
    }

    private static String normalizeFilter(String status) {
        String normalized = status == null || status.isBlank()
                ? STATUS_ACTIVE : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of(STATUS_ACTIVE, STATUS_INACTIVE, "ARCHIVED", "ALL").contains(normalized)) {
            throw new BusinessValidationException("LAB_TEST_CATEGORY_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        }
        return normalized;
    }

    private static String effectiveStatus(String status, Timestamp deletedAt) {
        return deletedAt == null ? status : "ARCHIVED";
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record LabTestCategoryRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @Size(max = 30) String status) { }

    public record LabTestCategoryStatusRequest(
            @NotBlank @Size(max = 30) String status,
            @NotBlank @Size(max = 500) String reason) { }

    public record LabTestCategoryResponse(UUID id, String code, String name, String description, String status,
                                          Instant createdAt, Instant updatedAt) { }
}
