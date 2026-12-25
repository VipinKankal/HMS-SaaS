package com.hms.modules.laboratory;

import com.hms.modules.laboratory.policy.LabResultTransitionPolicy;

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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.request.LabResultRequest;
import com.hms.modules.laboratory.dto.request.LabResultValueRequest;
import com.hms.modules.laboratory.dto.response.LabResultResponse;
import com.hms.modules.laboratory.entity.LabOrder;
import com.hms.modules.laboratory.entity.LabOrderItem;
import com.hms.modules.laboratory.entity.LabResult;
import com.hms.modules.laboratory.repository.LabOrderItemRepository;
import com.hms.modules.laboratory.repository.LabResultRepository;
import com.hms.modules.laboratory.repository.LabResultValueRepository;
import com.hms.modules.laboratory.service.LabOrderService;
import com.hms.modules.laboratory.service.LabResultService;
@ExtendWith(MockitoExtension.class)
class LabResultServiceTest {

    @Mock
    private LabResultRepository resultRepository;

    @Mock
    private LabResultValueRepository valueRepository;

    @Mock
    private LabOrderItemRepository itemRepository;

    @Mock
    private LabOrderService orderService;

    @Mock
    private LabResultTransitionPolicy transitionPolicy;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private LabResultService service;

    @Test
    void resultListRequiresLabResultViewPermission() {
        org.mockito.Mockito.doThrow(new AuthorizationException("ACCESS_DENIED", "Missing permission"))
                .when(authorizationService).requirePermission("LAB_RESULT_VIEW");

        assertThatThrownBy(() -> service.listByOrder(UUID.randomUUID()))
                .isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(orderService);
    }

    private LabOrderItem item(UUID id, UUID orderId) {
        LabOrderItem item = new LabOrderItem();
        item.setId(id);
        item.setLabOrderId(orderId);
        return item;
    }

    private LabOrder order(UUID organizationId) {
        LabOrder order = new LabOrder();
        order.setId(UUID.randomUUID());
        order.setOrganizationId(organizationId);
        order.setPatientId(UUID.randomUUID());
        return order;
    }

    @Test
    void enterCreatesResultForItemWithValues() {
        UUID organizationId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        LabOrderItem item = item(itemId, UUID.randomUUID());
        LabOrder order = order(organizationId);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(orderService.requireOrder(item.getLabOrderId())).thenReturn(order);
        when(resultRepository.findFirstByLabOrderItemIdOrderByCreatedAtDesc(itemId)).thenReturn(Optional.empty());
        when(resultRepository.save(any(LabResult.class))).thenAnswer(invocation -> {
            LabResult entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        LabResultRequest request = new LabResultRequest("Complete blood picture",
                List.of(new LabResultValueRequest("Haemoglobin", "14.2", "g/dL", "13-17", "NORMAL")));
        LabResultResponse response = service.enter(itemId, request);

        assertThat(response.status()).isEqualTo("RESULT_ENTERED");
        assertThat(response.enteredAt()).isNotNull();
        verify(valueRepository).saveAll(anyList());
    }

    @Test
    void finalizedResultCannotBeEnteredDirectly() {
        UUID itemId = UUID.randomUUID();
        LabOrderItem item = item(itemId, UUID.randomUUID());
        LabOrder order = order(UUID.randomUUID());
        LabResult finalized = new LabResult();
        finalized.setStatus("FINALIZED");
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(orderService.requireOrder(item.getLabOrderId())).thenReturn(order);
        when(resultRepository.findFirstByLabOrderItemIdOrderByCreatedAtDesc(itemId))
                .thenReturn(Optional.of(finalized));

        assertThatThrownBy(() -> service.enter(itemId, new LabResultRequest(null, List.of())))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("LAB_RESULT_FINALIZED"));
    }

    @Test
    void finalizeMarksItemCompleted() {
        UUID organizationId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        LabOrderItem item = item(itemId, UUID.randomUUID());
        LabOrder order = order(organizationId);
        LabResult result = new LabResult();
        result.setId(UUID.randomUUID());
        result.setLabOrderItemId(itemId);
        result.setStatus("VERIFIED");

        when(resultRepository.findById(result.getId())).thenReturn(Optional.of(result));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(orderService.requireOrder(item.getLabOrderId())).thenReturn(order);
        when(resultRepository.save(any(LabResult.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(itemRepository.save(any(LabOrderItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabResultResponse response = service.finalize(result.getId());

        assertThat(response.status()).isEqualTo("FINALIZED");
        assertThat(response.finalizedAt()).isNotNull();
        verify(itemRepository).save(argThat(saved ->
                "COMPLETED".equals(((LabOrderItem) saved).getStatus())));
    }

    @Test
    void verifySetsVerificationMetadata() {
        LabResult result = new LabResult();
        result.setId(UUID.randomUUID());
        result.setStatus("RESULT_ENTERED");
        result.setLabOrderItemId(UUID.randomUUID());
        UUID organizationId = UUID.randomUUID();
        when(resultRepository.findById(result.getId())).thenReturn(Optional.of(result));
        when(itemRepository.findById(result.getLabOrderItemId()))
                .thenReturn(Optional.of(item(result.getLabOrderItemId(), UUID.randomUUID())));
        when(orderService.requireOrder(any())).thenReturn(order(organizationId));
        when(resultRepository.save(any(LabResult.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabResultResponse response = service.verify(result.getId());

        assertThat(response.status()).isEqualTo("VERIFIED");
        assertThat(response.verifiedAt()).isNotNull();
    }

    @Test
    void amendSetsAmendedStatus() {
        LabResult result = new LabResult();
        result.setId(UUID.randomUUID());
        result.setStatus("FINALIZED");
        result.setLabOrderItemId(UUID.randomUUID());
        UUID organizationId = UUID.randomUUID();
        when(resultRepository.findById(result.getId())).thenReturn(Optional.of(result));
        when(itemRepository.findById(result.getLabOrderItemId()))
                .thenReturn(Optional.of(item(result.getLabOrderItemId(), UUID.randomUUID())));
        when(orderService.requireOrder(any())).thenReturn(order(organizationId));
        when(resultRepository.save(any(LabResult.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LabResultResponse response = service.amend(result.getId());

        assertThat(response.status()).isEqualTo("AMENDED");
        assertThat(response.amendedAt()).isNotNull();
    }
}