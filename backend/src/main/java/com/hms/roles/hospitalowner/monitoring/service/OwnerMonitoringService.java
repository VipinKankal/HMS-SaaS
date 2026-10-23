package com.hms.roles.hospitalowner.monitoring.service;

import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.doctor.entity.DoctorProfile;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.modules.opd.entity.OpdVisit;
import com.hms.modules.opd.repository.OpdVisitRepository;
import com.hms.roles.hospitalowner.monitoring.dto.OwnerDoctorMonitoringResponse;
import com.hms.roles.hospitalowner.monitoring.dto.OwnerMonitoringResponse;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * FLOW-05 / FLOW-06 view-only operational monitoring for the Hospital Owner.
 *
 * <p>Aggregates OPD queue and IPD bed/admission state plus a doctor directory
 * with operational counters, all scoped to the caller's organization with an
 * optional validated branch filter. No clinical workflow mutations exist here.</p>
 */
@Service
public class OwnerMonitoringService {

    private static final List<String> QUEUE_STATUSES = List.of("REGISTERED", "WAITING", "IN_CONSULTATION");
    private static final int RECENT_LIMIT = 10;

    private final AuthorizationService authorization;
    private final OpdVisitRepository opdVisitRepository;
    private final AdmissionRepository admissionRepository;
    private final BedRepository bedRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final BranchRepository branchRepository;

    public OwnerMonitoringService(AuthorizationService authorization,
                                  OpdVisitRepository opdVisitRepository,
                                  AdmissionRepository admissionRepository,
                                  BedRepository bedRepository,
                                  AppointmentRepository appointmentRepository,
                                  DoctorProfileRepository doctorProfileRepository,
                                  UserRepository userRepository,
                                  PatientRepository patientRepository,
                                  BranchRepository branchRepository) {
        this.authorization = authorization;
        this.opdVisitRepository = opdVisitRepository;
        this.admissionRepository = admissionRepository;
        this.bedRepository = bedRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.branchRepository = branchRepository;
    }

    // -------------------------------------------------------- OPD & IPD (FLOW-05)

    @Transactional(readOnly = true)
    public OwnerMonitoringResponse getOpdIpd(UUID branchId) {
        UUID organizationId = requireOwnerAndOrg();
        UUID branch = validateBranch(organizationId, branchId);
        Instant now = Instant.now();
        Instant todayStart = todayStart(now);

        Map<String, Long> statusCounts = new HashMap<>();
        for (Object[] row : opdVisitRepository.countStatusForOwner(organizationId, branch, todayStart, now)) {
            statusCounts.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        long registered = statusCounts.getOrDefault("REGISTERED", 0L);
        long waiting = statusCounts.getOrDefault("WAITING", 0L);
        long inConsultation = statusCounts.getOrDefault("IN_CONSULTATION", 0L);
        long completedToday = statusCounts.getOrDefault("COMPLETED", 0L);
        long cancelledToday = statusCounts.getOrDefault("CANCELLED", 0L);

        List<OpdVisit> recentVisits = opdVisitRepository.findRecentForOwner(
                organizationId, branch, null, PageRequest.of(0, RECENT_LIMIT));
        Map<UUID, Patient> patients = loadPatients(recentVisits.stream()
.map(opdVisit -> opdVisit.getPatientId()).filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)));
        List<OwnerMonitoringResponse.VisitRow> visitRows = new ArrayList<>();
        for (OpdVisit visit : recentVisits) {
            Patient patient = patients.get(visit.getPatientId());
            visitRows.add(new OwnerMonitoringResponse.VisitRow(
                    visit.getId(),
                    visit.getVisitNumber(),
                    patient == null ? null : patient.getUhid(),
                    patientName(patient),
                    resolveVisitDoctorName(visit.getDoctorId()),
                    visit.getStatus(),
                    visit.getCreatedAt(),
                    visit.getCompletedAt()));
        }

        long activeAdmissions = admissionRepository.countForOwner(
                organizationId, branch, "ADMITTED");
        long admittedToday = admissionRepository.countAdmittedBetween(
                organizationId, branch, todayStart, now);
        long dischargedToday = admissionRepository.countDischargedBetween(
                organizationId, branch, "DISCHARGED", todayStart, now);

        long totalBeds = 0;
        long occupiedBeds = 0;
        long availableBeds = 0;
        for (Object[] row : bedRepository.countStatusForOwner(organizationId, branch)) {
            String status = String.valueOf(row[0]);
            long count = ((Number) row[1]).longValue();
            totalBeds += count;
            if ("OCCUPIED".equals(status)) {
                occupiedBeds = count;
            } else if ("AVAILABLE".equals(status)) {
                availableBeds = count;
            }
        }
        long occupancyPercent = totalBeds > 0
                ? Math.round((occupiedBeds * 100.0) / totalBeds) : 0;

        List<Admission> recentAdmissions = admissionRepository.searchByOrgAndBranch(
                organizationId, branch, "ADMITTED", null, null,
                PageRequest.of(0, RECENT_LIMIT)).getContent();
        Map<UUID, Patient> admissionPatients = loadPatients(recentAdmissions.stream()
.map(admission -> admission.getPatientId()).filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)));
        List<OwnerMonitoringResponse.AdmissionRow> admissionRows = new ArrayList<>();
        for (Admission admission : recentAdmissions) {
            Patient patient = admissionPatients.get(admission.getPatientId());
            admissionRows.add(new OwnerMonitoringResponse.AdmissionRow(
                    admission.getId(),
                    admission.getAdmissionNumber(),
                    patient == null ? null : patient.getUhid(),
                    patientName(patient),
                    resolveProfileDoctorName(admission.getAdmittingDoctorId()),
                    admission.getStatus(),
                    admission.getAdmittedAt(),
                    admission.getDischargeAt()));
        }

        return new OwnerMonitoringResponse(
                organizationId, branch, now,
                new OwnerMonitoringResponse.OpdSummary(
                        registered, waiting, inConsultation, completedToday, cancelledToday,
                        registered + waiting + inConsultation, visitRows),
                new OwnerMonitoringResponse.IpdSummary(
                        activeAdmissions, admittedToday, dischargedToday,
                        totalBeds, occupiedBeds, availableBeds, occupancyPercent,
                        admissionRows));
    }

    // ---------------------------------------------------- Doctor monitoring (FLOW-06)

    @Transactional(readOnly = true)
    public OwnerDoctorMonitoringResponse getDoctors(UUID branchId) {
        UUID organizationId = requireOwnerAndOrg();
        UUID branch = validateBranch(organizationId, branchId);
        Instant now = Instant.now();
        Instant todayStart = todayStart(now);
        Instant thirtyDaysAgo = now.minus(30, java.time.temporal.ChronoUnit.DAYS);

        List<DoctorProfile> profiles = doctorProfileRepository.findByOrganization(organizationId, null);
        Set<UUID> userIds = new LinkedHashSet<>();
        for (DoctorProfile profile : profiles) {
            if (profile.getUserId() != null) {
                userIds.add(profile.getUserId());
            }
        }
        Map<UUID, User> users = new HashMap<>();
        if (!userIds.isEmpty()) {
            userRepository.findAllById(userIds).forEach(user -> users.put(user.getId(), user));
        }

        List<OwnerDoctorMonitoringResponse.DoctorRow> rows = new ArrayList<>();
        for (DoctorProfile profile : profiles) {
            User user = profile.getUserId() == null ? null : users.get(profile.getUserId());
            long appointmentsToday = appointmentRepository.countForOwner(
                    organizationId, branch, profile.getId(), null, todayStart, now);
            long openQueueToday = profile.getUserId() == null ? 0
                    : opdVisitRepository.countForOwnerAndStatuses(
                            organizationId, branch, profile.getUserId(), QUEUE_STATUSES, todayStart);
            long completedToday = profile.getUserId() == null ? 0
                    : opdVisitRepository.countForOwner(
                            organizationId, branch, profile.getUserId(), "COMPLETED",
                            todayStart, now);
            long completedVisits30d = profile.getUserId() == null ? 0
                    : opdVisitRepository.countForOwner(
                            organizationId, branch, profile.getUserId(), "COMPLETED",
                            thirtyDaysAgo, now);
            long activeAdmissions = admissionRepository.countForOwnerAndDoctor(
                    organizationId, branch, profile.getId(), "ADMITTED");
            rows.add(new OwnerDoctorMonitoringResponse.DoctorRow(
                    profile.getId(),
                    profile.getUserId(),
                    user == null ? "Doctor" : fullName(user),
                    user == null ? null : user.getEmail(),
                    profile.getSpecialization(),
                    profile.getQualification(),
                    profile.getStatus(),
                    appointmentsToday,
                    openQueueToday,
                    completedToday,
                    completedVisits30d,
                    activeAdmissions));
        }
        rows.sort(Comparator.comparing(row -> row.name(),
                Comparator.nullsLast((left, right) -> left.compareToIgnoreCase(right))));
        return new OwnerDoctorMonitoringResponse(organizationId, branch, now, rows);
    }

    // ----------------------------------------------------------------- Helpers

    private UUID requireOwnerAndOrg() {
        authorization.requireRole("HOSPITAL_OWNER");
        return authorization.requireOrganizationId();
    }

    private UUID validateBranch(UUID organizationId, UUID branchId) {
        if (branchId == null) {
            return null;
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("BRANCH_NOT_FOUND", "Branch not found"));
        if (branch.getOrganization() == null
                || !organizationId.equals(branch.getOrganization().getId())) {
            throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                    "Branch belongs to a different organization");
        }
        return branchId;
    }

    private static Instant todayStart(Instant now) {
        return LocalDate.ofInstant(now, ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private Map<UUID, Patient> loadPatients(Set<UUID> patientIds) {
        Map<UUID, Patient> patients = new HashMap<>();
        if (!patientIds.isEmpty()) {
            patientRepository.findAllById(patientIds)
                    .forEach(patient -> patients.put(patient.getId(), patient));
        }
        return patients;
    }

    private static String patientName(Patient patient) {
        if (patient == null) {
            return null;
        }
        String name = ((patient.getFirstName() == null ? "" : patient.getFirstName()) + " "
                + (patient.getLastName() == null ? "" : patient.getLastName())).trim();
        return name.isBlank() ? null : name;
    }

    private static String fullName(User user) {
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).trim();
        return name.isBlank() ? user.getEmail() : name;
    }

    /**
     * opd_visits.doctor_id historically stores a users.id; some rows may carry a
     * doctor_profiles.id. Resolve both shapes defensively.
     */
    private String resolveVisitDoctorName(UUID doctorId) {
        if (doctorId == null) {
            return null;
        }
        User user = userRepository.findById(doctorId).orElse(null);
        if (user != null) {
            return fullName(user);
        }
        return resolveProfileDoctorName(doctorId);
    }

    private String resolveProfileDoctorName(UUID doctorId) {
        if (doctorId == null) {
            return null;
        }
        return doctorProfileRepository.findById(doctorId)
                .map(profile -> profile.getUserId() == null ? null
                        : userRepository.findById(profile.getUserId()).map(OwnerMonitoringService::fullName)
                                .orElse(null))
                .orElseGet(() -> userRepository.findById(doctorId)
                        .map(OwnerMonitoringService::fullName).orElse(null));
    }
}
