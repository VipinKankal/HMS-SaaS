package com.hms.modules.appointment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.repository.PatientBillItemRepository;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.repository.PaymentMethodRepository;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.security.AuthorizationService;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class AppointmentBillingCancellationTest {
    @Mock private PatientBillRepository billRepository;
    @Mock private AuditService auditService;

    private AppointmentBillingService service;
    private Appointment appointment;
    private PatientBill bill;

    @BeforeEach
    void setUp() {
        service = new AppointmentBillingService(
                mock(AppointmentRepository.class),
                billRepository,
                mock(PatientBillItemRepository.class),
                mock(PaymentMethodRepository.class),
                mock(PatientReceiptRepository.class),
                mock(PatientPaymentService.class),
                null,
                mock(AuthorizationService.class),
                auditService,
                mock(JdbcTemplate.class));
        appointment = new Appointment();
        appointment.setId(UUID.randomUUID());
        appointment.setOrganizationId(UUID.randomUUID());
        appointment.setBranchId(UUID.randomUUID());
        appointment.setPatientId(UUID.randomUUID());

        bill = new PatientBill();
        bill.setId(UUID.randomUUID());
        bill.setAppointmentId(appointment.getId());
        bill.setOrganizationId(appointment.getOrganizationId());
        bill.setBranchId(appointment.getBranchId());
        bill.setPatientId(appointment.getPatientId());
        bill.setStatus("ISSUED");
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setOutstandingAmount(new BigDecimal("600"));
        when(billRepository.findByAppointmentIdForUpdate(appointment.getId()))
                .thenReturn(Optional.of(bill));
    }

    @Test
    void cancelsAnUnpaidConsultationInvoiceWithItsAppointment() {
        service.cancelUnpaidAppointmentBill(appointment);

        assertThat(bill.getStatus()).isEqualTo("CANCELLED");
        assertThat(bill.getOutstandingAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(billRepository).saveAndFlush(bill);
        verify(auditService).record(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void cancelsAnIssuedBillRegardlessOfStatusCasing() {
        bill.setStatus("issued");

        service.cancelUnpaidAppointmentBill(appointment);

        assertThat(bill.getStatus()).isEqualTo("CANCELLED");
        verify(billRepository).saveAndFlush(bill);
    }

    @Test
    void preservesAnInvoiceWhenAnyPaymentWasCollected() {
        bill.setPaidAmount(new BigDecimal("100"));
        bill.setOutstandingAmount(new BigDecimal("500"));

        service.cancelUnpaidAppointmentBill(appointment);

        assertThat(bill.getStatus()).isEqualTo("ISSUED");
        assertThat(bill.getOutstandingAmount()).isEqualByComparingTo("500");
        verify(billRepository, never()).saveAndFlush(bill);
        verify(auditService, never()).record(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void preservesAFullyPaidInvoice() {
        bill.setStatus("PAID");
        bill.setPaidAmount(new BigDecimal("600"));
        bill.setOutstandingAmount(BigDecimal.ZERO);

        service.cancelUnpaidAppointmentBill(appointment);

        assertThat(bill.getStatus()).isEqualTo("PAID");
        assertThat(bill.getOutstandingAmount()).isZero();
        verify(billRepository, never()).saveAndFlush(bill);
        verify(auditService, never()).record(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void refusesToCancelAnInvoiceOutsideTheAppointmentTenantAndBranch() {
        bill.setBranchId(UUID.randomUUID());

        assertThatThrownBy(() -> service.cancelUnpaidAppointmentBill(appointment))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(bill.getStatus()).isEqualTo("ISSUED");
        verify(billRepository, never()).save(bill);
    }
}
