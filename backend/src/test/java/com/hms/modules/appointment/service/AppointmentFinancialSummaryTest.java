package com.hms.modules.appointment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class AppointmentFinancialSummaryTest {
    @Mock private AppointmentRepository repository;
    @Mock private com.hms.security.AuthorizationService authorizationService;
    @Mock private JdbcTemplate jdbc;

    private AppointmentService service;
    private UUID organizationId;
    private UUID branchId;
    private UUID appointmentId;

    @BeforeEach
    void setUp() {
        service = new AppointmentService(repository, authorizationService, null, null, jdbc,
                null, null, null, null, null, null);
        organizationId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        appointmentId = UUID.randomUUID();
        lenient().when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        lenient().when(authorizationService.requireBranchId()).thenReturn(branchId);
    }

    @Test
    void returnsFinancialTotalsFromScopedSuccessfulPaymentsAndProcessedRefunds() throws Exception {
        Appointment appointment = appointment(organizationId, branchId);
        when(repository.findById(appointmentId)).thenReturn(Optional.of(appointment));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(), any(), any())).thenReturn(1);

        PreparedStatement statement = mock(PreparedStatement.class);
        Connection connection = mock(Connection.class);
        when(statement.getConnection()).thenReturn(connection);
        when(connection.createArrayOf(eq("uuid"), any(Object[].class))).thenReturn(mock(Array.class));
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.next()).thenReturn(true, false);
        lenient().when(resultSet.getObject("id", UUID.class)).thenReturn(appointmentId);
        when(resultSet.getBigDecimal("total_amount")).thenReturn(new BigDecimal("500.0000"));
        when(resultSet.getBigDecimal("gross_collected")).thenReturn(new BigDecimal("500.0000"));
        when(resultSet.getBigDecimal("total_refunded")).thenReturn(new BigDecimal("200.0000"));
        when(resultSet.getBigDecimal("outstanding_amount")).thenReturn(BigDecimal.ZERO);

        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            assertThat(sql).contains(
                    "a.organization_id=? and a.branch_id=?",
                    "pp.status in ('SUCCESS', 'COMPLETED')",
                    "r.status='PROCESSED'");
            PreparedStatementSetter setter = invocation.getArgument(1);
            setter.setValues(statement);
            verify(statement).setObject(2, organizationId);
            verify(statement).setObject(3, branchId);
            ResultSetExtractor<?> extractor = invocation.getArgument(2);
            return extractor.extractData(resultSet);
        }).when(jdbc).query(anyString(), any(PreparedStatementSetter.class), any(ResultSetExtractor.class));

        var response = service.get(appointmentId);

        assertThat(response.grossCollected()).isEqualByComparingTo("500.0000");
        assertThat(response.totalRefunded()).isEqualByComparingTo("200.0000");
        assertThat(response.netRetained()).isEqualByComparingTo("300.0000");
        assertThat(response.outstandingBalance()).isEqualByComparingTo("0");
        assertThat(response.paidAmount()).isEqualByComparingTo("300.0000");
    }

    @Test
    void deniesAppointmentFromAnotherOrganizationBeforeLoadingFinancialData() {
        Appointment appointment = appointment(UUID.randomUUID(), branchId);
        when(repository.findById(appointmentId)).thenReturn(Optional.of(appointment));

        assertThatThrownBy(() -> service.get(appointmentId)).isInstanceOf(ResourceNotFoundException.class);

        verify(jdbc, never()).query(anyString(), any(PreparedStatementSetter.class), any(ResultSetExtractor.class));
    }

    @Test
    void deniesAppointmentFromAnotherBranchBeforeLoadingFinancialData() {
        Appointment appointment = appointment(organizationId, UUID.randomUUID());
        when(repository.findById(appointmentId)).thenReturn(Optional.of(appointment));

        assertThatThrownBy(() -> service.get(appointmentId)).isInstanceOf(ResourceNotFoundException.class);

        verify(jdbc, never()).query(anyString(), any(PreparedStatementSetter.class), any(ResultSetExtractor.class));
    }

    private Appointment appointment(UUID organization, UUID branch) {
        Appointment appointment = new Appointment();
        appointment.setId(appointmentId);
        appointment.setOrganizationId(organization);
        appointment.setBranchId(branch);
        appointment.setPatientId(UUID.randomUUID());
        appointment.setDoctorId(UUID.randomUUID());
        return appointment;
    }
}
