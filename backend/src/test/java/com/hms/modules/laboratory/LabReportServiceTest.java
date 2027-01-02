package com.hms.modules.laboratory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.response.LabReportResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabReport;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabOrderRepository;
import com.hms.modules.laboratory.repository.LabReportRepository;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.laboratory.service.LabReportService;
import com.hms.modules.laboratory.service.LabReportPdfService;
import com.hms.modules.document.service.DocumentService;
import com.hms.modules.opd.service.NumberingService;
@ExtendWith(MockitoExtension.class)
class LabReportServiceTest {

    @Mock
    private LabReportRepository repository;

    @Mock
    private LabOrderRepository orderRepository;

    @Mock
    private LabOrderItemRepository itemRepository;

    @Mock
    private LabOrderService orderService;

    @Mock
    private NumberingService numberingService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @Mock
    private LabReportPdfService pdfService;

    @Mock
    private DocumentService documentService;

    @InjectMocks
    private LabReportService service;

    @Test
    void reportLookupRequiresLabResultViewPermission() {
        org.mockito.Mockito.doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(orderService).requireResultViewOrder(any());

        assertThatThrownBy(() -> service.getByOrder(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class);
    }

    private LabOrder order(UUID organizationId) {
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setBranchId(UUID.randomUUID());
        order.setPatientId(UUID.randomUUID());
        return order;
    }

    @Test
    void generateRejectsWhenTestsNotFinalized() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = order(organizationId);
        LabOrderItem pending = new LabOrderItem();
        pending.setId(UUID.randomUUID());
        pending.setStatus("PENDING");

        when(orderService.requireOrder(order.getId())).thenReturn(order);
        when(itemRepository.findByLabOrderId(order.getId())).thenReturn(List.of(pending));

        assertThatThrownBy(() -> service.generate(order.getId()))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("LAB_REPORT_INCOMPLETE"));
    }

    @Test
    void generateCreatesFinalizedReport() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        LabOrder order = order(organizationId);
        order.setBranchId(branchId);
        LabOrderItem completed = new LabOrderItem();
        completed.setId(UUID.randomUUID());
        completed.setStatus("COMPLETED");

        when(orderService.requireOrder(order.getId())).thenReturn(order);
        when(itemRepository.findByLabOrderId(order.getId())).thenReturn(List.of(completed));
        when(repository.findFirstByLabOrderIdOrderByCreatedAtDesc(order.getId())).thenReturn(Optional.empty());
        when(numberingService.next("LAB_REPORT", organizationId, branchId, "RPT-"))
                .thenReturn("RPT-000001");
        when(pdfService.generate(any(), any(), any())).thenReturn("%PDF-1.7".getBytes());
        UUID documentId = UUID.randomUUID();
        when(documentService.createLabReportDocument(any(), any(), any(), any())).thenReturn(documentId);
        when(repository.save(any(LabReport.class))).thenAnswer(invocation -> {
            LabReport entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(UUID.randomUUID());
            }
            return entity;
        });

        LabReportResponse response = service.generate(order.getId());

        assertThat(response.reportNumber()).isEqualTo("RPT-000001");
        assertThat(response.status()).isEqualTo("FINALIZED");
        assertThat(response.generatedAt()).isNotNull();
        assertThat(response.finalizedAt()).isNotNull();
        assertThat(response.documentId()).isEqualTo(documentId);
        verify(documentService).createLabReportDocument(
                eq(order.getPatientId()), eq(response.id()), eq("RPT-000001"), any(byte[].class));
        verify(orderService).markReported(order.getId());
    }

    @Test
    void getByOrderThrowsWhenNoReportExists() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = order(organizationId);
        when(orderService.requireResultViewOrder(order.getId())).thenReturn(order);
        when(repository.findFirstByLabOrderIdOrderByCreatedAtDesc(order.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByOrder(order.getId()))
                .isInstanceOf(com.hms.common.exception.ResourceNotFoundException.class);
    }
}