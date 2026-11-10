package com.hms.modules.saasbilling;

import com.hms.modules.saasbilling.policy.SaasInvoiceStatusTransitionPolicy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.saasbilling.dto.request.SaasPaymentRequest;
import com.hms.modules.saasbilling.dto.response.SaasPaymentResponse;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasPayment;
import com.hms.modules.saasbilling.entity.SaasReceipt;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasReceiptRepository;
import com.hms.modules.saasbilling.service.SaasPaymentService;
@ExtendWith(MockitoExtension.class)
class SaasPaymentServiceTest {

    @Mock
    private SaasPaymentRepository repository;
    @Mock
    private SaasInvoiceRepository invoiceRepository;
    @Mock
    private SaasReceiptRepository receiptRepository;
    @Mock
    private SaasInvoiceStatusTransitionPolicy transitionPolicy;
    @Mock
    private NumberingService numberingService;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private SaasPaymentService service;

    private void stubSuperAdmin() {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), Set.of("SUPER_ADMIN"), Set.of(), 1L);
        lenient().when(authorizationService.currentUser()).thenReturn(user);
    }

    private SaasInvoice invoice(String status, String paid, String outstanding) {
        SaasInvoice invoice = new SaasInvoice();
        invoice.setId(UUID.randomUUID());
        invoice.setOrganizationId(UUID.randomUUID());
        invoice.setBranchId(UUID.randomUUID());
        invoice.setStatus(status);
        invoice.setGrandTotal(new BigDecimal("1000.0000"));
        invoice.setPaidAmount(new BigDecimal(paid));
        invoice.setOutstandingAmount(new BigDecimal(outstanding));
        return invoice;
    }

    @Test
    void createAppliesPartialPaymentAndIssuesReceipt() {
        SaasInvoice invoice = invoice("ISSUED", "0", "1000.0000");
        stubSuperAdmin();
        when(invoiceRepository.findForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(SaasInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(numberingService.next("SAAS_PAYMENT", invoice.getOrganizationId(), invoice.getBranchId(), "SPAY-"))
                .thenReturn("SPAY-000001");
        when(numberingService.next("SAAS_RECEIPT", invoice.getOrganizationId(), invoice.getBranchId(), "SRCP-"))
                .thenReturn("SRCP-000001");
        when(receiptRepository.findBySaasPaymentId(any())).thenReturn(Optional.empty());
        when(repository.save(any(SaasPayment.class))).thenAnswer(inv -> {
            SaasPayment payment = inv.getArgument(0);
            payment.setId(UUID.randomUUID());
            return payment;
        });

        SaasPaymentResponse response = service.create(invoice.getId(),
                new SaasPaymentRequest(new BigDecimal("400.0000"), "INR", null));

        assertThat(response.amount()).isEqualByComparingTo("400.0000");
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("400.0000");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("600.0000");
        assertThat(invoice.getStatus()).isEqualTo("PARTIALLY_PAID");
        verify(transitionPolicy).validate("ISSUED", "PARTIALLY_PAID");
        verify(receiptRepository).save(any(SaasReceipt.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createMarksInvoicePaidWhenFullySettled() {
        SaasInvoice invoice = invoice("PARTIALLY_PAID", "600.0000", "400.0000");
        stubSuperAdmin();
        when(invoiceRepository.findForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(SaasInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(numberingService.next("SAAS_PAYMENT", invoice.getOrganizationId(), invoice.getBranchId(), "SPAY-"))
                .thenReturn("SPAY-000002");
        when(numberingService.next("SAAS_RECEIPT", invoice.getOrganizationId(), invoice.getBranchId(), "SRCP-"))
                .thenReturn("SRCP-000002");
        when(receiptRepository.findBySaasPaymentId(any())).thenReturn(Optional.empty());
        when(repository.save(any(SaasPayment.class))).thenAnswer(inv -> {
            SaasPayment payment = inv.getArgument(0);
            payment.setId(UUID.randomUUID());
            return payment;
        });

        service.create(invoice.getId(), new SaasPaymentRequest(new BigDecimal("400.0000"), "INR", null));

        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("1000.0000");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("0");
        assertThat(invoice.getStatus()).isEqualTo("PAID");
        verify(transitionPolicy).validate("PARTIALLY_PAID", "PAID");
    }

    @Test
    void createThrowsWhenAmountExceedsOutstanding() {
        SaasInvoice invoice = invoice("ISSUED", "0", "1000.0000");
        stubSuperAdmin();
        when(invoiceRepository.findForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.create(invoice.getId(),
                new SaasPaymentRequest(new BigDecimal("1000.0001"), "INR", null)))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(SaasPayment.class));
    }

    @Test
    void createThrowsWhenInvoiceNotPayable() {
        SaasInvoice invoice = invoice("DRAFT", "0", "1000.0000");
        stubSuperAdmin();
        when(invoiceRepository.findForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.create(invoice.getId(),
                new SaasPaymentRequest(new BigDecimal("100.0000"), "INR", null)))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any(SaasPayment.class));
    }

    @Test
    void createThrowsForOtherInvoice() {
        SaasInvoice invoice = invoice("ISSUED", "0", "1000.0000");
        stubSuperAdmin();
        when(invoiceRepository.findForUpdate(invoice.getId())).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(SaasInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(numberingService.next("SAAS_PAYMENT", invoice.getOrganizationId(), invoice.getBranchId(), "SPAY-"))
                .thenReturn("SPAY-000003");
        when(numberingService.next("SAAS_RECEIPT", invoice.getOrganizationId(), invoice.getBranchId(), "SRCP-"))
                .thenReturn("SRCP-000003");
        when(receiptRepository.findBySaasPaymentId(any())).thenReturn(Optional.empty());
        when(repository.save(any(SaasPayment.class))).thenAnswer(inv -> {
            SaasPayment payment = inv.getArgument(0);
            payment.setId(UUID.randomUUID());
            return payment;
        });

        SaasPaymentResponse response = service.create(invoice.getId(),
                new SaasPaymentRequest(new BigDecimal("100.0000"), "INR", null));
        assertThat(response.amount()).isEqualByComparingTo("100.0000");
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("100.0000");
    }
}
