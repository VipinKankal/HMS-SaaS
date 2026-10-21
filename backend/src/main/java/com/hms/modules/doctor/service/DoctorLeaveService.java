package com.hms.modules.doctor.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.doctor.dto.request.DoctorLeaveRequest;
import com.hms.modules.doctor.dto.response.DoctorLeaveResponse;
import com.hms.modules.doctor.entity.DoctorLeave;
import com.hms.modules.doctor.mapper.DoctorLeaveMapper;
import com.hms.modules.doctor.repository.DoctorLeaveRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
@Service
public class DoctorLeaveService {

    private static final String NOT_FOUND_CODE = "DOCTOR_LEAVE_NOT_FOUND";

    private final DoctorLeaveRepository repository;
    private final DoctorProfileRepository doctorRepository;
    private final DoctorAccessService access;

    public DoctorLeaveService(DoctorLeaveRepository repository, DoctorProfileRepository doctorRepository, DoctorAccessService access) {
        this.repository = repository;
        this.doctorRepository = doctorRepository; this.access = access;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorLeaveResponse> listByDoctor(UUID doctorId, int page, int size) {
        requireDoctor(doctorId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(DoctorLeave::getStartAt)));
        Page<DoctorLeave> results = repository.findByDoctorIdAndBranchId(doctorId, access.branch(), pageable);
        return PageResponse.from(results, DoctorLeaveMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveResponse> listByDoctor(UUID doctorId) {
        requireDoctor(doctorId);
        return repository.findByDoctorIdAndBranchId(doctorId, access.branch()).stream().map(DoctorLeaveMapper::toResponse).toList();
    }

    @Transactional
    public DoctorLeaveResponse create(UUID doctorId, DoctorLeaveRequest request) {
        if (request.startAt() == null || request.endAt() == null || !request.endAt().isAfter(request.startAt()))
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_LEAVE_INVALID", "End must be after start");
        requireDoctor(doctorId);
        DoctorLeave entity = new DoctorLeave();
        access.permission("DOCTOR_UPDATE"); access.requireBranch(request.branchId());
        DoctorLeaveMapper.apply(entity, request);
        entity.setDoctorId(doctorId);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return DoctorLeaveMapper.toResponse(saveAudited(entity));
    }

    @Transactional
    public void delete(UUID doctorId, UUID leaveId) {
        requireDoctor(doctorId);
        DoctorLeave entity = require(leaveId);
        if (entity.getDoctorId() != null && !entity.getDoctorId().equals(doctorId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Leave not found for doctor");
        }
        access.permission("DOCTOR_UPDATE"); entity.setStatus("INACTIVE"); saveAudited(entity);
    }

    private void requireDoctor(UUID doctorId) {
        access.requireDoctor(doctorId);
        if (doctorId == null || !doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
    }

    private DoctorLeave require(UUID id) {
        DoctorLeave entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Doctor leave not found"));
        access.requireBranch(entity.getBranchId()); return entity;
    }
    private DoctorLeave saveAudited(DoctorLeave entity) {
        if (entity.getStatus() == null) entity.setStatus("ACTIVE");
        DoctorLeave saved = repository.save(entity); access.audit("DoctorLeave", saved.getId()); return saved;
    }
}
