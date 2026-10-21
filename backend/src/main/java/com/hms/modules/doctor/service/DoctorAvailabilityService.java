package com.hms.modules.doctor.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.doctor.entity.DoctorBlockedSlot;
import com.hms.modules.doctor.entity.DoctorLeave;
import com.hms.modules.doctor.entity.DoctorSchedule;
import com.hms.modules.doctor.repository.DoctorBlockedSlotRepository;
import com.hms.modules.doctor.repository.DoctorLeaveRepository;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.repository.DoctorScheduleRepository;
@Service
public class DoctorAvailabilityService {

    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final DoctorBlockedSlotRepository blockedSlotRepository;
    private final DoctorProfileRepository doctorRepository;
    private final DoctorAccessService access;
    private final com.hms.modules.branch.repository.BranchRepository branches;

    public DoctorAvailabilityService(DoctorScheduleRepository scheduleRepository,
                                    DoctorLeaveRepository leaveRepository,
                                    DoctorBlockedSlotRepository blockedSlotRepository,
                                    DoctorProfileRepository doctorRepository, DoctorAccessService access,
                                    com.hms.modules.branch.repository.BranchRepository branches) {
        this.scheduleRepository = scheduleRepository;
        this.leaveRepository = leaveRepository;
        this.blockedSlotRepository = blockedSlotRepository;
        this.doctorRepository = doctorRepository;
        this.access = access; this.branches = branches;
    }

    @Transactional(readOnly = true)
    public boolean isAvailable(UUID doctorId, Instant startAt, Instant endAt) {
        access.requireDoctor(doctorId);
        if (doctorId == null || startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            return false;
        }
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("DOCTOR_NOT_FOUND", "Doctor not found");
        }
        if (!hasScheduleForSlot(doctorId, startAt, endAt)) {
            return false;
        }
        if (isOnLeave(doctorId, startAt, endAt)) {
            return false;
        }
        if (isBlocked(doctorId, startAt, endAt)) {
            return false;
        }
        return true;
    }

    private boolean hasScheduleForSlot(UUID doctorId, Instant startAt, Instant endAt) {
        List<DoctorSchedule> schedules = scheduleRepository.findByDoctorId(doctorId);
        if (schedules.isEmpty()) {
            return false;
        }
        var branch = branches.findById(access.branch()).orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
        ZoneId zone = ZoneId.of(branch.getTimezone() == null ? "UTC" : branch.getTimezone());
        LocalDateTime start = LocalDateTime.ofInstant(startAt, zone);
        LocalDateTime end = LocalDateTime.ofInstant(endAt, zone);
        if (!start.toLocalDate().equals(end.toLocalDate())) return false;
        for (DoctorSchedule schedule : schedules) {
            if (!access.branch().equals(schedule.getBranchId()) || !"ACTIVE".equals(schedule.getStatus())
                    || schedule.getEffectiveFrom() != null && start.toLocalDate().isBefore(schedule.getEffectiveFrom())
                    || schedule.getEffectiveTo() != null && start.toLocalDate().isAfter(schedule.getEffectiveTo())) continue;
            if (schedule.getStartTime() != null && schedule.getEndTime() != null) {
                if (start.toLocalTime().equals(schedule.getStartTime()) || start.toLocalTime().isAfter(schedule.getStartTime())) {
                    if (end.toLocalTime().equals(schedule.getEndTime()) || end.toLocalTime().isBefore(schedule.getEndTime()) ||
                            (end.toLocalTime().equals(schedule.getEndTime()))) {
                        if (schedule.getDayOfWeek() != null && schedule.getDayOfWeek().intValue() == start.getDayOfWeek().getValue()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private boolean isOnLeave(UUID doctorId, Instant startAt, Instant endAt) {
        List<DoctorLeave> leaves = leaveRepository.findByDoctorId(doctorId);
        for (DoctorLeave leave : leaves) {
            if (leave.getBranchId() != null && !access.branch().equals(leave.getBranchId())) continue;
            if (!java.util.Set.of("ACTIVE", "APPROVED").contains(leave.getStatus() == null ? "" : leave.getStatus())) continue;
            if (leave.getStartAt() != null && leave.getEndAt() != null) {
                if (startAt.isBefore(leave.getEndAt()) && endAt.isAfter(leave.getStartAt())) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isBlocked(UUID doctorId, Instant startAt, Instant endAt) {
        List<DoctorBlockedSlot> blocks = blockedSlotRepository.findByDoctorId(doctorId);
        for (DoctorBlockedSlot block : blocks) {
            if (block.getBranchId() != null && !access.branch().equals(block.getBranchId())) continue;
            if (!"ACTIVE".equals(block.getStatus())) continue;
            if (block.getStartAt() != null && block.getEndAt() != null) {
                if (startAt.isBefore(block.getEndAt()) && endAt.isAfter(block.getStartAt())) {
                    return true;
                }
            }
        }
        return false;
    }
}
