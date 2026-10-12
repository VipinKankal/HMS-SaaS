package com.hms.doctor;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DoctorScheduleService {

    private static final String NOT_FOUND_CODE = "DOCTOR_SCHEDULE_NOT_FOUND";

    private final DoctorScheduleRepository repository;
    private final DoctorProfileRepository doctorRepository;
    private final DoctorAccessService access;

    public DoctorScheduleService(DoctorScheduleRepository repository, DoctorProfileRepository doctorRepository, DoctorAccessService access) {
        this.repository = repository;
        this.doctorRepository = doctorRepository; this.access = access;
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
        return repository.findByDoctorIdAndBranchId(doctorId, access.branch()).stream().map(DoctorScheduleMapper::toResponse).toList();
    }

    @Transactional
    public DoctorScheduleResponse create(UUID doctorId, DoctorScheduleRequest request) {
        validate(request);
        requireDoctor(doctorId);
        DoctorSchedule entity = new DoctorSchedule();
        access.permission("DOCTOR_UPDATE"); access.requireBranch(request.branchId());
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
        access.permission("DOCTOR_UPDATE"); access.requireBranch(request.branchId());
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
        access.permission("DOCTOR_UPDATE"); entity.setStatus("INACTIVE"); saveAudited(entity);
    }

    private void requireDoctor(UUID doctorId) {
        access.requireDoctor(doctorId);
        if (doctorId == null || !doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
    }

    private DoctorSchedule require(UUID id) {
        DoctorSchedule entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Doctor schedule not found"));
        access.requireBranch(entity.getBranchId()); return entity;
    }
    private DoctorSchedule saveAudited(DoctorSchedule entity) {
        if (entity.getStatus() == null) entity.setStatus("ACTIVE");
        DoctorSchedule saved = repository.save(entity); access.audit("DoctorSchedule", saved.getId()); return saved;
    }
    private void validate(DoctorScheduleRequest request) {
        if (request.dayOfWeek() == null || request.dayOfWeek() < 1 || request.dayOfWeek() > 7
                || request.startTime() == null || request.endTime() == null || !request.endTime().isAfter(request.startTime())
                || request.slotDurationMinutes() != null && request.slotDurationMinutes() <= 0
                || request.effectiveTo() != null && request.effectiveFrom() != null && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_SCHEDULE_INVALID", "Schedule times and effective dates are invalid");
    }
}
