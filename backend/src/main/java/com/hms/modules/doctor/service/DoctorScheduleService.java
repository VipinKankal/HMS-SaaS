package com.hms.modules.doctor.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.doctor.dto.request.DoctorScheduleRequest;
import com.hms.modules.doctor.dto.response.DoctorScheduleResponse;
import com.hms.modules.doctor.entity.DoctorSchedule;
import com.hms.modules.doctor.mapper.DoctorScheduleMapper;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.repository.DoctorScheduleRepository;
import com.hms.modules.master.repository.DepartmentRepository;

@Service
public class DoctorScheduleService {

    private static final String NOT_FOUND_CODE = "DOCTOR_SCHEDULE_NOT_FOUND";

    private final DoctorScheduleRepository repository;
    private final DoctorProfileRepository doctorRepository;
    private final DoctorAccessService access;
    private final DepartmentRepository departmentRepository;

    public DoctorScheduleService(DoctorScheduleRepository repository, DoctorProfileRepository doctorRepository,
            DoctorAccessService access) {
        this(repository, doctorRepository, access, null);
    }

    @Autowired
    public DoctorScheduleService(DoctorScheduleRepository repository, DoctorProfileRepository doctorRepository,
            DoctorAccessService access, DepartmentRepository departmentRepository) {
        this.repository = repository;
        this.doctorRepository = doctorRepository;
        this.access = access;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorScheduleResponse> listByDoctor(UUID doctorId, int page, int size) {
        requireDoctor(doctorId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "dayOfWeek"));
        Page<DoctorSchedule> results = repository.findByDoctorIdAndBranchId(doctorId, access.branch(), pageable);
        return PageResponse.from(results, DoctorScheduleMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> listByDoctor(UUID doctorId) {
        requireDoctor(doctorId);
        return repository.findByDoctorIdAndBranchId(doctorId, access.branch()).stream()
                .map(DoctorScheduleMapper::toResponse).toList();
    }

    @Transactional
    public DoctorScheduleResponse create(UUID doctorId, DoctorScheduleRequest request) {
        validate(request);
        requireDoctor(doctorId);
        access.permission("DOCTOR_UPDATE");
        access.requireBranch(request.branchId());
        if (request.departmentId() != null && !departmentExistsInBranch(request.departmentId())) {
            throw new BusinessValidationException("DEPARTMENT_NOT_IN_BRANCH",
                    "Department does not belong to this branch");
        }
        DoctorSchedule entity = new DoctorSchedule();
        DoctorScheduleMapper.apply(entity, request);
        entity.setDoctorId(doctorId);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return DoctorScheduleMapper.toResponse(saveAudited(entity));
    }

    @Transactional
    public DoctorScheduleResponse update(UUID doctorId, UUID scheduleId, DoctorScheduleRequest request) {
        validate(request);
        requireDoctor(doctorId);
        DoctorSchedule entity = require(scheduleId);
        if (entity.getDoctorId() != null && !entity.getDoctorId().equals(doctorId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Schedule not found for doctor");
        }
        access.permission("DOCTOR_UPDATE");
        access.requireBranch(request.branchId());
        if (request.departmentId() != null && !departmentExistsInBranch(request.departmentId())) {
            throw new BusinessValidationException("DEPARTMENT_NOT_IN_BRANCH",
                    "Department does not belong to this branch");
        }
        DoctorScheduleMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return DoctorScheduleMapper.toResponse(saveAudited(entity));
    }

    @Transactional
    public void delete(UUID doctorId, UUID scheduleId) {
        requireDoctor(doctorId);
        DoctorSchedule entity = require(scheduleId);
        if (entity.getDoctorId() != null && !entity.getDoctorId().equals(doctorId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Schedule not found for doctor");
        }
        access.permission("DOCTOR_UPDATE");
        entity.setStatus("INACTIVE");
        saveAudited(entity);
    }

    private void requireDoctor(UUID doctorId) {
        access.requireDoctor(doctorId);
        if (doctorId == null || !doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
    }

    private DoctorSchedule require(UUID id) {
        DoctorSchedule entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Doctor schedule not found"));
        access.requireBranch(entity.getBranchId());
        return entity;
    }

    private DoctorSchedule saveAudited(DoctorSchedule entity) {
        if (entity.getStatus() == null)
            entity.setStatus("ACTIVE");
        DoctorSchedule saved = repository.save(entity);
        access.audit("DoctorSchedule", saved.getId());
        return saved;
    }

    private void validate(DoctorScheduleRequest request) {
        if (request.dayOfWeek() == null || request.dayOfWeek() < 1 || request.dayOfWeek() > 7
                || request.startTime() == null || request.endTime() == null
                || !request.endTime().isAfter(request.startTime())
                || request.slotDurationMinutes() != null && request.slotDurationMinutes() <= 0
                || request.effectiveTo() != null && request.effectiveFrom() != null
                        && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_SCHEDULE_INVALID",
                    "Schedule times and effective dates are invalid");
    }

    private boolean departmentExistsInBranch(UUID departmentId) {
        return departmentRepository != null
                && departmentRepository.existsByIdAndOrganizationIdAndBranchId(departmentId, access.organization(),
                        access.branch());
    }
}
