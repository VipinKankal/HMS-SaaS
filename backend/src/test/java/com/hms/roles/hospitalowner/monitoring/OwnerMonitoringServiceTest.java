package com.hms.roles.hospitalowner.monitoring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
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
import com.hms.roles.hospitalowner.monitoring.service.OwnerMonitoringService;
import com.hms.modules.patient.entity.Patient;
import com.hms.modules.patient.repository.PatientRepository;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class OwnerMonitoringServiceTest {

    @Mock private AuthorizationService authorization;
    @Mock private OpdVisitRepository opdVisitRepository;
    @Mock private AdmissionRepository admissionRepository;
    @Mock private BedRepository bedRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private BranchRepository branchRepository;

    private OwnerMonitoringService service;

    private final UUID organizationId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new OwnerMonitoringService(authorization, opdVisitRepository, admissionRepository,
                bedRepository, appointmentRepository, doctorProfileRepository, userRepository,
                patientRepository, branchRepository);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
    }

    @Test
    void opdIpdAggregatesQueueBedsAndAdmissionsOrgScoped() {
        when(opdVisitRepository.countStatusForOwner(eq(organizationId), isNull(),
                any(Instant.class), any(Instant.class))).thenReturn(List.of(
                new Object[]{"REGISTERED", 2L},
                new Object[]{"WAITING", 3L},
                new Object[]{"IN_CONSULTATION", 1L},
                new Object[]{"COMPLETED", 4L},
                new Object[]{"CANCELLED", 1L}));

        UUID patientId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        OpdVisit visit = new OpdVisit();
        visit.setId(UUID.randomUUID());
        visit.setVisitNumber("OPD-0001");
        visit.setPatientId(patientId);
        visit.setDoctorId(doctorId);
        visit.setStatus("WAITING");
        visit.setCreatedAt(Instant.now());
        when(opdVisitRepository.findRecentForOwner(eq(organizationId), isNull(), isNull(),
                any(PageRequest.class))).thenReturn(List.of(visit));

        Patient patient = mock(Patient.class);
        when(patient.getId()).thenReturn(patientId);
        when(patient.getUhid()).thenReturn("UHID-1");
        when(patient.getFirstName()).thenReturn("Ravi");
        when(patient.getLastName()).thenReturn("Kumar");
        when(patientRepository.findAllById(Set.of(patientId))).thenReturn(List.of(patient));
        User doctorUser = mock(User.class);
        when(doctorUser.getFirstName()).thenReturn("Meena");
        when(doctorUser.getLastName()).thenReturn("Shah");
        when(userRepository.findById(doctorId)).thenReturn(Optional.of(doctorUser));

        when(admissionRepository.countForOwner(eq(organizationId), isNull(), eq("ADMITTED")))
                .thenReturn(7L);
        when(admissionRepository.countAdmittedBetween(eq(organizationId), isNull(),
                any(Instant.class), any(Instant.class))).thenReturn(2L);
        when(admissionRepository.countDischargedBetween(eq(organizationId), isNull(), eq("DISCHARGED"),
                any(Instant.class), any(Instant.class))).thenReturn(1L);

        when(bedRepository.countStatusForOwner(eq(organizationId), isNull()))
                .thenReturn(List.of(new Object[]{"AVAILABLE", 8L}, new Object[]{"OCCUPIED", 2L}));

        Admission admission = new Admission();
        admission.setId(UUID.randomUUID());
        admission.setAdmissionNumber("ADM-0007");
        admission.setPatientId(patientId);
        admission.setStatus("ADMITTED");
        admission.setAdmittedAt(Instant.now());
        when(admissionRepository.searchByOrgAndBranch(eq(organizationId), isNull(), eq("ADMITTED"),
                isNull(), isNull(), any(PageRequest.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(admission)));

        OwnerMonitoringResponse response = service.getOpdIpd(null);

        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.opd().registered()).isEqualTo(2);
        assertThat(response.opd().waiting()).isEqualTo(3);
        assertThat(response.opd().inConsultation()).isEqualTo(1);
        assertThat(response.opd().openQueue()).isEqualTo(6);
        assertThat(response.opd().completedToday()).isEqualTo(4);
        OwnerMonitoringResponse.VisitRow visitRow = response.opd().recentVisits().get(0);
        assertThat(visitRow.patientName()).isEqualTo("Ravi Kumar");
        assertThat(visitRow.patientUhid()).isEqualTo("UHID-1");
        assertThat(visitRow.doctorName()).isEqualTo("Meena Shah");

        assertThat(response.ipd().activeAdmissions()).isEqualTo(7);
        assertThat(response.ipd().admittedToday()).isEqualTo(2);
        assertThat(response.ipd().dischargedToday()).isEqualTo(1);
        assertThat(response.ipd().totalBeds()).isEqualTo(10);
        assertThat(response.ipd().occupiedBeds()).isEqualTo(2);
        assertThat(response.ipd().availableBeds()).isEqualTo(8);
        assertThat(response.ipd().occupancyPercent()).isEqualTo(20);
        assertThat(response.ipd().recentAdmissions()).hasSize(1);
        assertThat(response.ipd().recentAdmissions().get(0).patientName()).isEqualTo("Ravi Kumar");
    }

    @Test
    void opdIpdRejectsBranchOwnedByAnotherOrganization() {
        UUID branchId = UUID.randomUUID();
        Branch branch = mock(Branch.class);
        com.hms.modules.organization.entity.Organization otherOrg =
                mock(com.hms.modules.organization.entity.Organization.class);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(branch.getOrganization()).thenReturn(otherOrg);
        when(otherOrg.getId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.getOpdIpd(branchId))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void doctorsAggregatesOperationalCounters() {
        UUID branchId = UUID.randomUUID();
        Branch branch = mock(Branch.class);
        com.hms.modules.organization.entity.Organization organization =
                mock(com.hms.modules.organization.entity.Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(branch.getOrganization()).thenReturn(organization);

        UUID profileId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        DoctorProfile profile = new DoctorProfile();
        profile.setId(profileId);
        profile.setUserId(userId);
        profile.setSpecialization("Orthopedics");
        profile.setStatus("ACTIVE");
        when(doctorProfileRepository.findByOrganization(organizationId, null))
                .thenReturn(List.of(profile));

        User user = mock(User.class);
        when(user.getId()).thenReturn(userId);
        when(user.getFirstName()).thenReturn("Anil");
        when(user.getLastName()).thenReturn("Rao");
        when(user.getEmail()).thenReturn("anil.rao@example.test");
        when(userRepository.findAllById(Set.of(userId))).thenReturn(List.of(user));

        when(appointmentRepository.countForOwner(eq(organizationId), eq(branchId), eq(profileId),
                isNull(), any(Instant.class), any(Instant.class))).thenReturn(5L);
        when(opdVisitRepository.countForOwnerAndStatuses(eq(organizationId), eq(branchId), eq(userId),
                any(), any(Instant.class))).thenReturn(3L);
        when(opdVisitRepository.countForOwner(eq(organizationId), eq(branchId), eq(userId),
                eq("COMPLETED"), any(Instant.class), any(Instant.class))).thenReturn(9L);
        when(admissionRepository.countForOwnerAndDoctor(eq(organizationId), eq(branchId),
                eq(profileId), eq("ADMITTED"))).thenReturn(2L);

        OwnerDoctorMonitoringResponse response = service.getDoctors(branchId);

        assertThat(response.doctors()).hasSize(1);
        OwnerDoctorMonitoringResponse.DoctorRow row = response.doctors().get(0);
        assertThat(row.name()).isEqualTo("Anil Rao");
        assertThat(row.email()).isEqualTo("anil.rao@example.test");
        assertThat(row.specialization()).isEqualTo("Orthopedics");
        assertThat(row.appointmentsToday()).isEqualTo(5);
        assertThat(row.openQueueToday()).isEqualTo(3);
        assertThat(row.completedToday()).isGreaterThanOrEqualTo(0);
        assertThat(row.activeAdmissions()).isEqualTo(2);
    }
}
