package com.hms.modules.receptionist.service;

import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.doctor.dto.response.DoctorProfileResponse;
import com.hms.modules.doctor.dto.response.DoctorScheduleResponse;
import com.hms.modules.doctor.mapper.DoctorProfileMapper;
import com.hms.modules.doctor.mapper.DoctorScheduleMapper;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.repository.DoctorScheduleRepository;
import com.hms.security.AuthorizationService;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Branch-scoped booking lookup; it deliberately exposes no doctor-management operations. */
@Service
public class ReceptionistDoctorReadService {
    private final DoctorProfileRepository doctors;
    private final DoctorScheduleRepository schedules;
    private final AuthorizationService authorization;

    public ReceptionistDoctorReadService(DoctorProfileRepository doctors, DoctorScheduleRepository schedules,
                                         AuthorizationService authorization) {
        this.doctors = doctors;
        this.schedules = schedules;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorProfileResponse> list(String status, int page, int size) {
        authorization.requirePermission("APPOINTMENT_VIEW");
        return PageResponse.from(doctors.findByOrganizationAndBranch(authorization.requireOrganizationId(),
                authorization.requireBranchId(), status, PageRequests.of(page, size, Sort.by("createdAt"))), DoctorProfileMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorScheduleResponse> schedules(UUID doctorId, int page, int size) {
        authorization.requirePermission("APPOINTMENT_VIEW");
        UUID organization = authorization.requireOrganizationId();
        UUID branch = authorization.requireBranchId();
        if (!doctors.existsByIdAndOrganizationAndBranch(doctorId, organization, branch)) {
            throw new com.hms.common.exception.ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found for this branch");
        }
        return PageResponse.from(schedules.findByDoctorIdAndBranchId(doctorId, branch,
            PageRequests.of(page, size, Sort.by("dayOfWeek"))),
            DoctorScheduleMapper::toResponse);
    }
}
