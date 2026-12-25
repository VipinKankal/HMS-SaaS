package com.hms.modules.doctor.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.ConflictException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.doctor.dto.request.DoctorProfileRequest;
import com.hms.modules.doctor.dto.response.DoctorBookingOptionResponse;
import com.hms.modules.doctor.dto.response.DoctorProfileResponse;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.mapper.DoctorProfileMapper;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
@Service
public class DoctorProfileService {

    private static final String NOT_FOUND_CODE = "DOCTOR_NOT_FOUND";

    private final DoctorProfileRepository repository;
    private final com.hms.modules.user.repository.UserRepository userRepository;
    private final DoctorAccessService access;

    public DoctorProfileService(DoctorProfileRepository repository,
                                com.hms.modules.user.repository.UserRepository userRepository, DoctorAccessService access) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorProfileResponse> list(String status, String specialization, int page, int size) {
        access.permission("DOCTOR_VIEW");
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt"));
        Page<DoctorProfile> results = access.isSuperAdmin()
                ? repository.search(access.organization(), status, specialization, pageable)
                : repository.findByOrganizationAndBranch(
                        access.organization(), access.branch(), status, specialization, pageable);
        return PageResponse.from(results, DoctorProfileMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public java.util.List<DoctorBookingOptionResponse> bookingOptions(UUID departmentId) {
        access.permission("DOCTOR_VIEW");
        return repository.findBookingOptions(access.organization(), access.branch(), departmentId);
    }

    @Transactional(readOnly = true)
    public DoctorProfileResponse get(UUID id) {
        access.requireDoctor(id);
        return DoctorProfileMapper.toResponse(require(id));
    }

    @Transactional
    public DoctorProfileResponse create(DoctorProfileRequest request) {
        access.permission("DOCTOR_CREATE"); access.requireUser(request.userId());
        if (request.userId() != null && !userRepository.existsById(request.userId())) {
            throw new ResourceNotFoundException("USER_NOT_FOUND", "User not found");
        }
        requireNoOtherActiveProfile(request.userId(), null, request.status());
        DoctorProfile entity = new DoctorProfile();
        DoctorProfileMapper.apply(entity, request);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        DoctorProfile saved = repository.save(entity); access.audit("DoctorProfile", saved.getId());
        return DoctorProfileMapper.toResponse(saved);
    }

    @Transactional
    public DoctorProfileResponse update(UUID id, DoctorProfileRequest request) {
        access.permission("DOCTOR_UPDATE"); access.requireDoctor(id); access.requireUser(request.userId());
        DoctorProfile entity = require(id);
        if (request.userId() != null && !userRepository.existsById(request.userId())) {
            throw new ResourceNotFoundException("USER_NOT_FOUND", "User not found");
        }
        requireNoOtherActiveProfile(request.userId(), id, request.status());
        DoctorProfileMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return DoctorProfileMapper.toResponse(repository.save(entity));
    }

    @Transactional
    public DoctorProfileResponse updateStatus(UUID id, String status) {
        access.permission("DOCTOR_UPDATE"); access.requireDoctor(id);
        DoctorProfile entity = require(id);
        requireNoOtherActiveProfile(entity.getUserId(), id, status);
        entity.setStatus(status);
        entity.setUpdatedAt(Instant.now());
        DoctorProfile saved = repository.save(entity);
        access.audit("DoctorProfileStatusChanged", saved.getId());
        return DoctorProfileMapper.toResponse(saved);
    }

    private DoctorProfile require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Doctor not found"));
    }

    private void requireNoOtherActiveProfile(UUID userId, UUID excludedId, String status) {
        if (!"ACTIVE".equalsIgnoreCase(status)) {
            return;
        }
        boolean anotherActiveProfile = excludedId == null
                ? repository.existsByUserIdAndStatus(userId, "ACTIVE")
                : repository.existsByUserIdAndStatusAndIdNot(userId, "ACTIVE", excludedId);
        if (anotherActiveProfile) {
            throw new ConflictException("DOCTOR_PROFILE_ALREADY_ACTIVE",
                    "This user already has an active doctor profile");
        }
    }
}
