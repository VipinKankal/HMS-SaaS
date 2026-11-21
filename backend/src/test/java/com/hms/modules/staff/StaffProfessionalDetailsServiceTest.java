package com.hms.modules.staff;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.staff.dto.request.StaffProfessionalDetailsRequest;
import com.hms.modules.staff.service.StaffProfessionalDetailsService;
import com.hms.modules.staff.service.StaffScopeService;
import com.hms.modules.user.entity.User;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffProfessionalDetailsServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private StaffScopeService scope;
    @Mock private AuthorizationService authorization;

    @Test
    void updatesTrimmedAddressAndProfileFieldsWithoutDroppingOtherDetails() throws Exception {
        UUID staffId = UUID.randomUUID();
        User staff = mock(User.class);
        when(scope.requireStaff(staffId)).thenReturn(staff);
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<String>>any(), eq(staffId)))
                .thenReturn(List.of("RECEPTIONIST"));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        StaffProfessionalDetailsService service =
                new StaffProfessionalDetailsService(jdbc, new ObjectMapper(), scope, authorization);

        service.updateProfileDetails(staffId, receptionistDetails());

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> parameters = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(sql.capture(), parameters.capture());
        assertTrue(sql.getValue().contains("details = details || cast(? as jsonb)"));
        @SuppressWarnings("unchecked")
        var detailsPatch = new ObjectMapper().readValue((String) parameters.getValue()[0], java.util.Map.class);
        assertEquals("10 Main Street, Northfield", detailsPatch.get("residentialAddress"));
        assertEquals("Front Desk", detailsPatch.get("designation"));
        assertEquals(staffId, parameters.getValue()[6]);
        verify(authorization).requirePermission("USER_UPDATE");
        verify(scope).requireStaff(staffId);
    }

    @Test
    void reportsWhenProfessionalDetailsDoNotExist() {
        UUID staffId = UUID.randomUUID();
        User staff = mock(User.class);
        when(scope.requireStaff(staffId)).thenReturn(staff);
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<String>>any(), eq(staffId)))
                .thenReturn(List.of());
        StaffProfessionalDetailsService service =
                new StaffProfessionalDetailsService(jdbc, new ObjectMapper(), scope, authorization);

        BusinessValidationException error = assertThrows(
                BusinessValidationException.class,
                () -> service.updateProfileDetails(staffId, receptionistDetails()));

        assertEquals("STAFF_DETAILS_NOT_FOUND", error.getCode());
    }

    @Test
    void rejectsJoiningDateThatIsNotAfterDateOfBirth() {
        StaffProfessionalDetailsService service =
                new StaffProfessionalDetailsService(jdbc, new ObjectMapper(), scope, authorization);
        StaffProfessionalDetailsRequest details = new StaffProfessionalDetailsRequest(
                "FEMALE", LocalDate.of(1990, 4, 20), "10 Main Street, Northfield",
                "Certificate", null, null, null, null, null, "Front Desk", "FULL_TIME",
                LocalDate.of(1990, 4, 20), null, "Main desk", null, null, null, null);

        BusinessValidationException error = assertThrows(
                BusinessValidationException.class, () -> service.validate("RECEPTIONIST", details));

        assertEquals("STAFF_JOINING_DATE_INVALID", error.getCode());
    }

    @Test
    void synchronizesDoctorCredentialsAndSpecialtyToDoctorProfile() throws Exception {
        UUID staffId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User staff = mock(User.class);
        when(staff.getOrganizationId()).thenReturn(organizationId);
        when(scope.requireStaff(staffId)).thenReturn(staff);
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<String>>any(), eq(staffId)))
                .thenReturn(List.of("DOCTOR"));
        when(jdbc.queryForObject(anyString(), eq(UUID.class), any(Object[].class))).thenReturn(organizationId);
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class))).thenReturn(false);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        StaffProfessionalDetailsService service =
                new StaffProfessionalDetailsService(jdbc, new ObjectMapper(), scope, authorization);

        service.updateProfileDetails(staffId, doctorDetails());

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> parameters = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc, times(2)).update(sql.capture(), parameters.capture());

        assertTrue(sql.getAllValues().get(0).contains("details = details || cast(? as jsonb)"));
        @SuppressWarnings("unchecked")
        var detailsPatch = new ObjectMapper().readValue((String) parameters.getAllValues().get(0)[0],
                java.util.Map.class);
        assertEquals("Consultant", detailsPatch.get("doctorLevel"));
        assertEquals(8.5d, detailsPatch.get("experienceYears"));
        assertEquals("In-person, Online", detailsPatch.get("consultationModes"));

        assertTrue(sql.getAllValues().get(1).startsWith("update doctor_profiles"));
        assertTrue(sql.getAllValues().get(1).contains("experience_years = ?"));
        assertEquals("REG-111", parameters.getAllValues().get(1)[0]);
        assertEquals("MBBS", parameters.getAllValues().get(1)[1]);
        assertEquals("Cardiology", parameters.getAllValues().get(1)[2]);
        assertEquals(new BigDecimal("8.5"), parameters.getAllValues().get(1)[3]);
        assertEquals(staffId, parameters.getAllValues().get(1)[4]);
    }

    private static StaffProfessionalDetailsRequest receptionistDetails() {
        return new StaffProfessionalDetailsRequest(
                "FEMALE", null, "  10 Main Street, Northfield  ",
                "Certificate", null, null, null, null, null, "Front Desk", "FULL_TIME",
                null, null, "Main desk", null, null, null, null);
    }

    private static StaffProfessionalDetailsRequest doctorDetails() {
        return new StaffProfessionalDetailsRequest(
                "FEMALE", null, "10 Main Street, Northfield",
                "MBBS", "REG-111", "Medical Board", "North District", "Cardiology", new BigDecimal("8.5"),
                "Consultant", "FULL_TIME", null, null, null, null, null, "In-person, Online", "Consultant");
    }
}
