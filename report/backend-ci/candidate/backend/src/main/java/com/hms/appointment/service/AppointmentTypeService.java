package com.hms.modules.appointment.service;



import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.appointment.dto.request.AppointmentTypeRequest;
import com.hms.modules.appointment.dto.response.AppointmentTypeResponse;
import com.hms.modules.appointment.entity.AppointmentType;
import com.hms.modules.appointment.mapper.AppointmentTypeMapper;
import com.hms.modules.appointment.repository.AppointmentTypeRepository;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
@Service
public class AppointmentTypeService {

    private static final String NOT_FOUND_CODE = "APPOINTMENT_TYPE_NOT_FOUND";

    private final AppointmentTypeRepository repository;
    private final com.hms.security.AuthorizationService authorization;

    public AppointmentTypeService(AppointmentTypeRepository repository, com.hms.security.AuthorizationService authorization) {
        this.repository = repository;
        this.authorization=authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentTypeResponse> list(String status, int page, int size) {
        authorization.requirePermission("APPOINTMENT_VIEW");
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(AppointmentType::getName)));
        Page<AppointmentType> results = repository.search(authorization.requireOrganizationId(),authorization.requireBranchId(),status,pageable);
        return PageResponse.from(results, AppointmentTypeMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public AppointmentTypeResponse get(UUID id) {
        authorization.requirePermission("APPOINTMENT_VIEW");
        return AppointmentTypeMapper.toResponse(require(id));
    }

    @Transactional
    public AppointmentTypeResponse create(AppointmentTypeRequest request) {
        authorization.requirePermission("APPOINTMENT_TYPE_MANAGE");
        validateBranch(request.branchId());
        AppointmentType entity = new AppointmentType();
        AppointmentTypeMapper.apply(entity, request);
        entity.setOrganizationId(authorization.requireOrganizationId());
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return AppointmentTypeMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public AppointmentTypeResponse update(UUID id, AppointmentTypeRequest request) {
        authorization.requirePermission("APPOINTMENT_TYPE_MANAGE");
        validateBranch(request.branchId());
        AppointmentType entity = require(id);
        AppointmentTypeMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return AppointmentTypeMapper.toResponse(repository.save(entity));
    }

    private AppointmentType require(UUID id) {
        return repository.findById(id).filter(t -> authorization.requireOrganizationId().equals(t.getOrganizationId())
                && (t.getBranchId()==null || authorization.requireBranchId().equals(t.getBranchId()))).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Appointment type not found"));
    }
    private void validateBranch(UUID branch) {
        if (branch!=null && !authorization.requireBranchId().equals(branch)) throw new ResourceNotFoundException("BRANCH_NOT_FOUND","Branch not found");
    }
}
