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
import com.hms.modules.doctor.dto.request.DoctorBlockedSlotRequest;
import com.hms.modules.doctor.dto.response.DoctorBlockedSlotResponse;
import com.hms.modules.doctor.entity.DoctorBlockedSlot;
import com.hms.modules.doctor.mapper.DoctorBlockedSlotMapper;
import com.hms.modules.doctor.repository.DoctorBlockedSlotRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
@Service
public class DoctorBlockedSlotService {

    private static final String NOT_FOUND_CODE = "DOCTOR_BLOCKED_SLOT_NOT_FOUND";

    private final DoctorBlockedSlotRepository repository;
    private final DoctorProfileRepository doctorRepository;
    private final DoctorAccessService access;

    public DoctorBlockedSlotService(DoctorBlockedSlotRepository repository,
                                    DoctorProfileRepository doctorRepository, DoctorAccessService access) {
        this.repository = repository;
        this.doctorRepository = doctorRepository; this.access = access;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorBlockedSlotResponse> listByDoctor(UUID doctorId, int page, int size) {
        requireDoctor(doctorId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(DoctorBlockedSlot::getStartAt)));
        Page<DoctorBlockedSlot> results = repository.findByDoctorIdAndBranchId(doctorId, access.branch(), pageable);
        return PageResponse.from(results, DoctorBlockedSlotMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<DoctorBlockedSlotResponse> listByDoctor(UUID doctorId) {
        requireDoctor(doctorId);
        return repository.findByDoctorIdAndBranchId(doctorId, access.branch()).stream().map(DoctorBlockedSlotMapper::toResponse).toList();
    }

    @Transactional
    public DoctorBlockedSlotResponse create(UUID doctorId, DoctorBlockedSlotRequest request) {
        if (request.startAt() == null || request.endAt() == null || !request.endAt().isAfter(request.startAt()))
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_BLOCK_INVALID", "End must be after start");
        requireDoctor(doctorId);
        DoctorBlockedSlot entity = new DoctorBlockedSlot();
        access.permission("DOCTOR_UPDATE"); access.requireBranch(request.branchId());
        DoctorBlockedSlotMapper.apply(entity, request);
        entity.setDoctorId(doctorId);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return DoctorBlockedSlotMapper.toResponse(saveAudited(entity));
    }

    @Transactional
    public void delete(UUID doctorId, UUID slotId) {
        requireDoctor(doctorId);
        DoctorBlockedSlot entity = require(slotId);
        if (entity.getDoctorId() != null && !entity.getDoctorId().equals(doctorId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Blocked slot not found for doctor");
        }
        access.permission("DOCTOR_UPDATE"); entity.setStatus("INACTIVE"); saveAudited(entity);
    }

    private void requireDoctor(UUID doctorId) {
        access.requireDoctor(doctorId);
        if (doctorId == null || !doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
    }

    private DoctorBlockedSlot require(UUID id) {
        DoctorBlockedSlot entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Doctor blocked slot not found"));
        access.requireBranch(entity.getBranchId()); return entity;
    }
    private DoctorBlockedSlot saveAudited(DoctorBlockedSlot entity) {
        if (entity.getStatus() == null) entity.setStatus("ACTIVE");
        DoctorBlockedSlot saved = repository.save(entity); access.audit("DoctorBlockedSlot", saved.getId()); return saved;
    }
}
