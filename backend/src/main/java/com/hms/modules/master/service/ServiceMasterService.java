package com.hms.modules.master.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.master.dto.request.ServiceMasterRequest;
import com.hms.modules.master.dto.response.ServiceMasterResponse;
import com.hms.modules.master.dto.request.ServiceCustomValueRequest;
import com.hms.modules.master.dto.response.ServiceCustomValueResponse;
import com.hms.modules.master.entity.ServiceMaster;
import com.hms.modules.master.mapper.ServiceMasterMapper;
import com.hms.modules.master.repository.ServiceMasterRepository;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.code.ServiceCodeService;

@Service
public class ServiceMasterService {

    private static final String NOT_FOUND_CODE = "SERVICE_MASTER_NOT_FOUND";
    private static final String DUPLICATE_CODE = "SERVICE_MASTER_CODE_CONFLICT";
    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String AUDIT_MODULE = "MASTER";
    private static final String AUDIT_ENTITY_TYPE = "ServiceMaster";
    private static final Set<String> SERVICE_CATEGORIES = Set.of(
            "LABORATORY", "RADIOLOGY", "IPD_PACKAGE", "WARD_ROOM_BED");

    private final ServiceMasterRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;
    private final ServiceCodeService serviceCodes;

    public ServiceMasterService(ServiceMasterRepository repository,
            AuthorizationService authorizationService,
            AuditService auditService, JdbcTemplate jdbc, ServiceCodeService serviceCodes) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.jdbc = jdbc;
        this.serviceCodes = serviceCodes;
    }

    @Transactional(readOnly = true)
    public PageResponse<ServiceMasterResponse> list(String status, UUID departmentId, int page, int size) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER", "RECEPTIONIST");
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<ServiceMaster> results = repository.search(authorizationService.requireOrganizationId(),
                authorizationService.requireBranchId(), status == null || status.isBlank() ? null : status,
                departmentId, pageRequest);
        return PageResponse.from(results, ServiceMasterMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ServiceMasterResponse get(UUID id) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        ServiceMaster entity = require(id);
        scope(entity);
        return ServiceMasterMapper.toResponse(entity);
    }

    @Transactional
    public ServiceMasterResponse create(ServiceMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        ServiceMaster entity = new ServiceMaster();
        ServiceMasterMapper.apply(entity, request);
        entity.setOrganizationId(organizationId);
        entity.setBranchId(branchId);
        entity.setServiceCategory(normalizeCategory(request.serviceCategory(), entity.getServiceType()));
        entity.setCode(serviceCodes.next(codePrefix(entity.getServiceCategory())));
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, entity.getCode())) {
            throw new ConflictException(DUPLICATE_CODE, "Generated service code already exists");
        }
        applyDefaultStatus(entity);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        ServiceMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SERVICE_MASTER_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return ServiceMasterMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ServiceCustomValueResponse> customValues(UUID serviceId) {
        authorizationService.requireAnyRole("HOSPITAL_ADMIN", "HOSPITAL_OWNER");
        ServiceMaster service = require(serviceId); scope(service);
        return jdbc.query("select id, service_id, field_key, custom_value, created_at from service_custom_values where service_id=? order by field_key",
                (rs, n) -> new ServiceCustomValueResponse(rs.getObject("id", UUID.class), serviceId,
                        rs.getString("field_key"), rs.getString("custom_value"), rs.getTimestamp("created_at").toInstant()), serviceId);
    }

    @Transactional
    public ServiceCustomValueResponse saveCustomValue(UUID serviceId, ServiceCustomValueRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        ServiceMaster service = require(serviceId); scope(service);
        UUID id = UUID.randomUUID();
        jdbc.update("insert into service_custom_values(id,service_id,field_key,custom_value) values(?,?,?,?) " +
                "on conflict(service_id,field_key) do update set custom_value=excluded.custom_value",
                id, serviceId, request.fieldKey().trim(), request.customValue().trim());
        Map<String,Object> row = jdbc.queryForMap("select id, created_at from service_custom_values where service_id=? and field_key=?",
                serviceId, request.fieldKey().trim());
        jdbc.update("insert into service_audit_logs(id,service_id,action,new_value,changed_by) values(?,?,?,cast(? as jsonb),?)",
                UUID.randomUUID(), serviceId, "CUSTOM_VALUE_UPSERT", "{\"fieldKey\":\"" + request.fieldKey().trim() + "\",\"customValue\":\"" + request.customValue().trim().replace("\"", "\\\"") + "\"}", authorizationService.currentUserId());
        return new ServiceCustomValueResponse((UUID) row.get("id"), serviceId, request.fieldKey().trim(), request.customValue().trim(),
                ((java.sql.Timestamp) row.get("created_at")).toInstant());
    }

    @Transactional
    public ServiceMasterResponse update(UUID id, ServiceMasterRequest request) {
        authorizationService.requireRole("HOSPITAL_ADMIN");
        ServiceMaster entity = require(id);
        scope(entity);
        ServiceMasterMapper.apply(entity, request);
        entity.setServiceCategory(normalizeCategory(request.serviceCategory(), entity.getServiceType()));
        applyDefaultStatus(entity);
        entity.setUpdatedAt(Instant.now());
        ServiceMaster saved = repository.save(entity);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SERVICE_MASTER_UPDATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return ServiceMasterMapper.toResponse(saved);
    }

    private static void applyDefaultStatus(ServiceMaster entity) {
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus(DEFAULT_STATUS);
        }
    }

    private static String normalizeCategory(String category, String type) {
        if (category == null || category.isBlank()) return categoryFromType(type);
        String normalized = category.trim().toUpperCase(Locale.ROOT);
        if (!SERVICE_CATEGORIES.contains(normalized)) {
            throw new BusinessValidationException("SERVICE_CATEGORY_INVALID",
                    "serviceCategory must be one of " + SERVICE_CATEGORIES);
        }
        return normalized;
    }

    private static String categoryFromType(String type) {
        if (type == null) return "WARD_ROOM_BED";
        String value = type.toUpperCase();
        if (value.contains("LAB")) return "LABORATORY";
        if (value.contains("RADIO")) return "RADIOLOGY";
        if (value.contains("IPD") || value.contains("PACKAGE")) return "IPD_PACKAGE";
        return "WARD_ROOM_BED";
    }

    private static String codePrefix(String category) {
        return switch (category) {
            case "LABORATORY" -> "LAB";
            case "RADIOLOGY" -> "RAD";
            case "IPD_PACKAGE" -> "IPD";
            default -> "SVC";
        };
    }

    private ServiceMaster require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Service master not found"));
    }

    private void scope(ServiceMaster entity) {
        authorizationService.requireOrganizationMatch(entity.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(entity.getBranchId()))
            throw new com.hms.common.exception.AuthorizationException("BRANCH_ACCESS_DENIED",
                    "Service belongs to another branch");
    }
}
