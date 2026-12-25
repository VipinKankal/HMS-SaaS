package com.hms.modules.laboratory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.common.exception.AuthorizationException;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabSampleRequest;
import com.hms.modules.laboratory.dto.response.LabSampleResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabSample;
import com.hms.modules.laboratory.repository.LabSampleRepository;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.laboratory.service.LabSampleService;
@ExtendWith(MockitoExtension.class)
class LabSampleServiceTest {

    @Mock
    private LabSampleRepository repository;

    @Mock
    private LabOrderService orderService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private LabSampleService service;

    @Test
    void sampleQueueRequiresLabOrderViewPermission() {
        org.mockito.Mockito.doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requirePermission("LAB_ORDER_VIEW");

        assertThatThrownBy(() -> service.list(null, null, 0, 20))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(repository, orderService);
    }

    private LabOrder order(UUID organizationId, UUID id) {
        LabOrder order = new LabOrder();
        order.setId(id);
        order.setOrganizationId(organizationId);
        order.setPatientId(UUID.randomUUID());
        return order;
    }

    @Test
    void collectGeneratesBarcodeWhenNoneProvided() {
        UUID organizationId = UUID.randomUUID();
        LabOrder order = order(organizationId, UUID.randomUUID());
        when(orderService.requireOrder(order.getId())).thenReturn(order);
        when(repository.save(any(LabSample.class))).thenAnswer(invocation -> {
            LabSample entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        LabSampleResponse response = service.collect(order.getId(), new LabSampleRequest(null, null, null, null));

        assertThat(response.id()).isNotNull();
        assertThat(response.barcode()).startsWith("SMP-");
        assertThat(response.status()).isEqualTo("COLLECTED");
        assertThat(response.collectedAt()).isNotNull();
    }

    @Test
    void receiveMovesCollectedSampleToReceived() {
        UUID organizationId = UUID.randomUUID();
        LabSample sample = new LabSample();
        sample.setId(UUID.randomUUID());
        sample.setLabOrderId(UUID.randomUUID());
        sample.setStatus("COLLECTED");
        LabOrder order = order(organizationId, sample.getLabOrderId());
        when(repository.findById(sample.getId())).thenReturn(java.util.Optional.of(sample));
        when(orderService.requireOrder(order.getId())).thenReturn(order);
        when(repository.save(any(LabSample.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabSampleResponse response = service.receive(sample.getId());

        assertThat(response.status()).isEqualTo("RECEIVED");
        assertThat(response.receivedAt()).isNotNull();
    }

    @Test
    void rejectRequiresAReason() {
        assertThatThrownBy(() -> service.reject(UUID.randomUUID(), "  "))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void rejectRecordsReason() {
        UUID organizationId = UUID.randomUUID();
        LabSample sample = new LabSample();
        sample.setId(UUID.randomUUID());
        sample.setLabOrderId(UUID.randomUUID());
        sample.setStatus("COLLECTED");
        LabOrder order = order(organizationId, sample.getLabOrderId());
        when(repository.findById(sample.getId())).thenReturn(java.util.Optional.of(sample));
        when(orderService.requireOrder(order.getId())).thenReturn(order);
        when(repository.save(any(LabSample.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabSampleResponse response = service.reject(sample.getId(), "Clotted sample");

        assertThat(response.status()).isEqualTo("REJECTED");
        assertThat(response.rejectedReason()).isEqualTo("Clotted sample");
        assertThat(response.rejectedAt()).isNotNull();
    }

    @Test
    void listScopesSamplesToTheCurrentBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.currentUser()).thenReturn(new AuthenticatedUser(
                UUID.randomUUID(), organizationId, branchId, Set.of(), Set.of(), 0));
        when(repository.search(eq(organizationId), eq(branchId), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, 0, 20);

        verify(repository).search(eq(organizationId), eq(branchId), isNull(), isNull(), any(Pageable.class));
    }
}