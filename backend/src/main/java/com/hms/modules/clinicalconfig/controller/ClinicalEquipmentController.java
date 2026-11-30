package com.hms.modules.clinicalconfig.controller;

import com.hms.common.code.ServiceCodeService;
import com.hms.common.catalog.MasterRecordStatus;
import com.hms.common.exception.BusinessValidationException;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/clinical-equipment")
public class ClinicalEquipmentController {

    private final JdbcTemplate jdbc;
    private final AuthorizationService authorization;
    private final ServiceCodeService serviceCodes;
    private final AuditService auditService;

    public ClinicalEquipmentController(JdbcTemplate jdbc, AuthorizationService authorization,
                                       ServiceCodeService serviceCodes, AuditService auditService) {
        this.jdbc = jdbc;
        this.authorization = authorization;
        this.serviceCodes = serviceCodes;
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ClinicalEquipmentResponse>>> list(
            @RequestParam String discipline,
            @RequestParam(required = false) String status,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String normalizedDiscipline = normalizeDiscipline(discipline);
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        String normalizedStatus = normalizeFilter(status);
        String sql = "select id, discipline, code, name, equipment_type, description, status, deleted_at, created_at, updated_at "
                + "from clinical_equipment where organization_id = ? and branch_id = ? and discipline = ? "
                + "and (? = 'ALL' or (? = 'ARCHIVED' and deleted_at is not null) "
                + "or (? <> 'ARCHIVED' and deleted_at is null and status = ?)) order by name";
        List<Object> parameters = new java.util.ArrayList<>(List.of(organizationId, branchId, normalizedDiscipline));
        parameters.add(normalizedStatus);
        parameters.add(normalizedStatus);
        parameters.add(normalizedStatus);
        parameters.add(normalizedStatus);
        List<ClinicalEquipmentResponse> records = jdbc.query(sql,
                (rs, row) -> new ClinicalEquipmentResponse(
                        rs.getObject("id", UUID.class), rs.getString("discipline"), rs.getString("code"),
                        rs.getString("name"), rs.getString("equipment_type"), rs.getString("description"),
                        effectiveStatus(rs.getString("status"), rs.getTimestamp("deleted_at")),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant()),
                parameters.toArray());
        return ResponseEntity.ok(ApiResponse.success(records, "Clinical equipment retrieved", requestId));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<ClinicalEquipmentResponse>> create(
            @Valid @RequestBody ClinicalEquipmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String discipline = normalizeDiscipline(request.discipline());
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        UUID id = UUID.randomUUID();
        String code = serviceCodes.next("LABORATORY".equals(discipline) ? "LE" : "RE");
        String status = normalizeStatus(request.status());
        Instant now = Instant.now();
        jdbc.update("insert into clinical_equipment(id, organization_id, branch_id, discipline, code, name, "
                        + "equipment_type, description, status, created_by, created_at, updated_at) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, organizationId, branchId, discipline, code, request.name().trim(),
                request.equipmentType().trim(), trim(request.description()), status,
                authorization.currentUserId(), Timestamp.from(now), Timestamp.from(now));
        auditService.record(AuditService.AuditEntry.of("CLINICAL_CONFIG", "CLINICAL_EQUIPMENT_CREATE",
                "ClinicalEquipment", id));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                new ClinicalEquipmentResponse(id, discipline, code, request.name().trim(),
                        request.equipmentType().trim(), trim(request.description()), status, now, now),
                "Clinical equipment created", requestId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ClinicalEquipmentResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody ClinicalEquipmentRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String discipline = normalizeDiscipline(request.discipline());
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        ClinicalEquipmentResponse existing = require(id, organizationId, branchId, discipline);
        if ("ARCHIVED".equals(existing.status()))
            throw new com.hms.common.exception.ConflictException(
                    "CLINICAL_EQUIPMENT_ARCHIVED", "Archived equipment cannot be edited");
        String status = normalizeStatus(request.status());
        if (request.status() != null && !request.status().isBlank() && !status.equals(existing.status()))
            throw new com.hms.common.exception.ConflictException(
                    "CLINICAL_EQUIPMENT_STATUS_WORKFLOW_REQUIRED", "Use the status workflow and provide a reason");
        Instant updatedAt = Instant.now();
        jdbc.update("update clinical_equipment set name = ?, equipment_type = ?, description = ?, status = ?, "
                        + "updated_at = ? where id = ? and organization_id = ? and branch_id = ?",
                request.name().trim(), request.equipmentType().trim(), trim(request.description()), status,
                Timestamp.from(updatedAt), id, organizationId, branchId);
        auditService.record(AuditService.AuditEntry.of("CLINICAL_CONFIG", "CLINICAL_EQUIPMENT_UPDATE",
                "ClinicalEquipment", id));
        return ResponseEntity.ok(ApiResponse.success(
                new ClinicalEquipmentResponse(id, discipline, existing.code(), request.name().trim(),
                        request.equipmentType().trim(), trim(request.description()), status, existing.createdAt(),
                        updatedAt),
                "Clinical equipment updated", requestId));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<ClinicalEquipmentResponse>> changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody ClinicalEquipmentStatusRequest request,
            @RequestParam String discipline,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String normalizedDiscipline = normalizeDiscipline(discipline);
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        ClinicalEquipmentResponse existing = require(id, organizationId, branchId, normalizedDiscipline);
        String status = normalizeLifecycleStatus(request.status());
        if (existing.status().equals(status))
            throw new com.hms.common.exception.ConflictException(
                    "CLINICAL_EQUIPMENT_STATUS_UNCHANGED", "Equipment is already in the requested status");
        Instant updatedAt = Instant.now();
        String storedStatus = MasterRecordStatus.stored(status);
        Timestamp deletedAt = "ARCHIVED".equals(status) ? Timestamp.from(updatedAt) : null;
        jdbc.update("update clinical_equipment set status = ?, deleted_at = ?, updated_at = ? "
                        + "where id = ? and organization_id = ? and branch_id = ?",
                storedStatus, deletedAt, Timestamp.from(updatedAt), id, organizationId, branchId);
        auditService.record(AuditService.AuditEntry.of("CLINICAL_CONFIG", "CLINICAL_EQUIPMENT_STATUS_CHANGED",
                "ClinicalEquipment", id).withSnapshot(java.util.Map.of("status", existing.status()),
                        java.util.Map.of("status", status, "reason", request.reason().trim())));
        return ResponseEntity.ok(ApiResponse.success(
                new ClinicalEquipmentResponse(id, normalizedDiscipline, existing.code(), existing.name(),
                        existing.equipmentType(), existing.description(), status, existing.createdAt(), updatedAt),
                "Clinical equipment status updated", requestId));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<ClinicalEquipmentResponse>> delete(
            @PathVariable UUID id,
            @Valid @RequestBody ClinicalEquipmentStatusRequest request,
            @RequestParam String discipline,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        ClinicalEquipmentStatusRequest archive = new ClinicalEquipmentStatusRequest("ARCHIVED", request.reason());
        return changeStatus(id, archive, discipline, requestId);
    }

    @DeleteMapping("/{id}/permanent")
    @Transactional
    public ResponseEntity<Void> hardDelete(
            @PathVariable UUID id,
            @RequestParam String discipline) {
        authorization.requireRole("HOSPITAL_ADMIN");
        String normalizedDiscipline = normalizeDiscipline(discipline);
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.requireBranchId();
        ClinicalEquipmentResponse existing =
                requireForUpdate(id, organizationId, branchId, normalizedDiscipline);
        if (!"ARCHIVED".equals(existing.status())) {
            throw new com.hms.common.exception.ConflictException(
                    "CLINICAL_EQUIPMENT_HARD_DELETE_ARCHIVED_ONLY",
                    "Only archived clinical equipment can be permanently deleted");
        }
        auditService.record(AuditService.AuditEntry.of(
                "CLINICAL_CONFIG", "CLINICAL_EQUIPMENT_HARD_DELETED", "ClinicalEquipment", id)
                .withOrganization(organizationId)
                .withSnapshot(java.util.Map.of("code", existing.code(), "name", existing.name()),
                        java.util.Map.of("permanentDeletion", true)));
        int deleted = jdbc.update(
                "delete from clinical_equipment where id = ? and organization_id = ? and branch_id = ? "
                        + "and discipline = ? and deleted_at is not null",
                id, organizationId, branchId, normalizedDiscipline);
        if (deleted != 1) {
            throw new ResourceNotFoundException("CLINICAL_EQUIPMENT_NOT_FOUND", "Clinical equipment not found");
        }
        return ResponseEntity.noContent().build();
    }

    private ClinicalEquipmentResponse require(UUID id, UUID organizationId, UUID branchId, String discipline) {
        return jdbc.query("select id, discipline, code, name, equipment_type, description, status, deleted_at, created_at, updated_at "
                        + "from clinical_equipment where id = ? and organization_id = ? and branch_id = ? "
                        + "and discipline = ?",
                (rs, row) -> new ClinicalEquipmentResponse(
                        rs.getObject("id", UUID.class), rs.getString("discipline"), rs.getString("code"),
                        rs.getString("name"), rs.getString("equipment_type"), rs.getString("description"),
                        effectiveStatus(rs.getString("status"), rs.getTimestamp("deleted_at")),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant()),
                id, organizationId, branchId, discipline).stream().findFirst().orElseThrow(() ->
                new ResourceNotFoundException("CLINICAL_EQUIPMENT_NOT_FOUND", "Clinical equipment not found"));
    }

    private ClinicalEquipmentResponse requireForUpdate(
            UUID id, UUID organizationId, UUID branchId, String discipline) {
        return jdbc.query("select id, discipline, code, name, equipment_type, description, status, deleted_at, created_at, updated_at "
                        + "from clinical_equipment where id = ? and organization_id = ? and branch_id = ? "
                        + "and discipline = ? for update",
                (rs, row) -> new ClinicalEquipmentResponse(
                        rs.getObject("id", UUID.class), rs.getString("discipline"), rs.getString("code"),
                        rs.getString("name"), rs.getString("equipment_type"), rs.getString("description"),
                        effectiveStatus(rs.getString("status"), rs.getTimestamp("deleted_at")),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant()),
                id, organizationId, branchId, discipline).stream().findFirst().orElseThrow(() ->
                new ResourceNotFoundException("CLINICAL_EQUIPMENT_NOT_FOUND", "Clinical equipment not found"));
    }

    private static String normalizeDiscipline(String value) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!"LABORATORY".equals(normalized) && !"RADIOLOGY".equals(normalized)) {
            throw new BusinessValidationException("CLINICAL_EQUIPMENT_DISCIPLINE_INVALID",
                    "Discipline must be LABORATORY or RADIOLOGY");
        }
        return normalized;
    }

    private static String normalizeStatus(String value) {
        String normalized = value == null || value.isBlank() ? "ACTIVE" : value.trim().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw new BusinessValidationException("CLINICAL_EQUIPMENT_STATUS_INVALID",
                    "Clinical equipment status must be ACTIVE or INACTIVE");
        }
        return normalized;
    }

    private static String normalizeLifecycleStatus(String value) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ACTIVE", "INACTIVE", "ARCHIVED").contains(normalized))
            throw new BusinessValidationException("CLINICAL_EQUIPMENT_STATUS_INVALID",
                    "Clinical equipment status must be ACTIVE, INACTIVE or ARCHIVED");
        return normalized;
    }

    private static String normalizeFilter(String value) {
        String normalized = value == null || value.isBlank() ? "ACTIVE" : value.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ACTIVE", "INACTIVE", "ARCHIVED", "ALL").contains(normalized))
            throw new BusinessValidationException("CLINICAL_EQUIPMENT_STATUS_FILTER_INVALID",
                    "Status filter must be ACTIVE, INACTIVE, ARCHIVED or ALL");
        return normalized;
    }

    private static String effectiveStatus(String status, java.sql.Timestamp deletedAt) {
        return deletedAt == null ? status : "ARCHIVED";
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record ClinicalEquipmentRequest(
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 150) String equipmentType,
            @Size(max = 1000) String description,
            @Size(max = 30) String status,
            @NotBlank @Size(max = 20) String discipline) { }

    public record ClinicalEquipmentStatusRequest(
            @NotBlank @Size(max = 30) String status,
            @NotBlank @Size(max = 500) String reason) { }

    public record ClinicalEquipmentResponse(UUID id, String discipline, String code, String name,
                                            String equipmentType, String description, String status,
                                            Instant createdAt, Instant updatedAt) { }
}
