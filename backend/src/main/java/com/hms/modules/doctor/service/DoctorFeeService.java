package com.hms.modules.doctor.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.doctor.dto.request.DoctorFeeRequest;
import com.hms.modules.doctor.dto.response.DoctorFeeResponse;
import com.hms.modules.doctor.entity.DoctorFee;
import com.hms.modules.doctor.mapper.DoctorFeeMapper;
import com.hms.modules.doctor.repository.DoctorFeeRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
@Service
public class DoctorFeeService {

    private static final String NOT_FOUND_CODE = "DOCTOR_FEE_NOT_FOUND";

    private final DoctorFeeRepository repository;
    private final DoctorProfileRepository doctorRepository;
    private final DoctorAccessService access;
    private final com.hms.modules.appointment.repository.AppointmentTypeRepository appointmentTypeRepository;

    public DoctorFeeService(DoctorFeeRepository repository, DoctorProfileRepository doctorRepository, DoctorAccessService access,
                            com.hms.modules.appointment.repository.AppointmentTypeRepository appointmentTypeRepository) {
        this.repository = repository;
        this.doctorRepository = doctorRepository; this.access = access;
        this.appointmentTypeRepository = appointmentTypeRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorFeeResponse> listByDoctor(UUID doctorId, int page, int size) {
        requireDoctor(doctorId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(DoctorFee::getEffectiveFrom)));
        Page<DoctorFee> results = repository.findByDoctorIdAndBranchId(doctorId, access.branch(), pageable);
        return PageResponse.from(results, DoctorFeeMapper::toResponse);
    }

    @Transactional
    public DoctorFeeResponse create(UUID doctorId, DoctorFeeRequest request) {
        access.requireFeePublication();
        validate(request);
        requireDoctor(doctorId);
        access.permission("DOCTOR_UPDATE"); access.requireBranch(request.branchId());
        if (request.appointmentTypeId() != null && !appointmentTypeExists(request.appointmentTypeId())) {
            throw new com.hms.common.exception.BusinessValidationException("APPOINTMENT_TYPE_NOT_AVAILABLE",
                    "Appointment type not found in this branch organization");
        }
        DoctorFee entity = new DoctorFee();
        DoctorFeeMapper.apply(entity, request);
        entity.setDoctorId(doctorId);
        Instant now = Instant.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return DoctorFeeMapper.toResponse(saveAudited(entity));
    }

    @Transactional
    public DoctorFeeResponse update(UUID doctorId, UUID feeId, DoctorFeeRequest request) {
        access.requireFeePublication();
        validate(request);
        requireDoctor(doctorId);
        DoctorFee entity = require(feeId);
        if (entity.getDoctorId() != null && !entity.getDoctorId().equals(doctorId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Fee not found for doctor");
        }
        access.permission("DOCTOR_UPDATE"); access.requireBranch(request.branchId());
        if (request.appointmentTypeId() != null && !appointmentTypeExists(request.appointmentTypeId())) {
            throw new com.hms.common.exception.BusinessValidationException("APPOINTMENT_TYPE_NOT_AVAILABLE",
                    "Appointment type not found in this branch organization");
        }
        DoctorFeeMapper.apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return DoctorFeeMapper.toResponse(saveAudited(entity));
    }

    @Transactional
    public DoctorFeeResponse updateStatus(UUID doctorId, UUID feeId, String status) {
        access.requireFeePublication();
        requireDoctor(doctorId);
        DoctorFee entity = require(feeId);
        if (entity.getDoctorId() != null && !entity.getDoctorId().equals(doctorId)) {
            throw new ResourceNotFoundException(NOT_FOUND_CODE, "Fee not found for doctor");
        }
        access.permission("DOCTOR_UPDATE"); entity.setStatus(status);
        entity.setUpdatedAt(Instant.now());
        return DoctorFeeMapper.toResponse(saveAudited(entity));
    }

    private void requireDoctor(UUID doctorId) {
        access.requireDoctor(doctorId);
        if (doctorId == null || !doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
    }

    private DoctorFee require(UUID id) {
        DoctorFee entity = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Doctor fee not found"));
        access.requireBranch(entity.getBranchId()); return entity;
    }
    private DoctorFee saveAudited(DoctorFee entity) {
        if (entity.getStatus() == null) entity.setStatus("ACTIVE");
        DoctorFee saved = repository.save(entity); access.audit("DoctorFee", saved.getId()); return saved;
    }
    private void validate(DoctorFeeRequest request) {
        if (request.fee() == null || request.fee().signum() < 0
                || request.effectiveTo() != null && request.effectiveFrom() != null && request.effectiveTo().isBefore(request.effectiveFrom()))
            throw new com.hms.common.exception.BusinessValidationException("DOCTOR_FEE_INVALID", "Fee and effective dates are invalid");
    }

    private boolean appointmentTypeExists(UUID appointmentTypeId) {
        return appointmentTypeRepository != null
                && appointmentTypeRepository.existsAvailable(appointmentTypeId, access.organization(), access.branch());
    }
}
