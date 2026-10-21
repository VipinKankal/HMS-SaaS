package com.hms.modules.master;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.master.dto.request.BloodGroupMasterRequest;
import com.hms.modules.master.dto.response.BloodGroupMasterResponse;
import com.hms.modules.master.entity.BloodGroupMaster;
import com.hms.modules.master.repository.BloodGroupMasterRepository;
import com.hms.modules.master.service.BloodGroupMasterService;
@ExtendWith(MockitoExtension.class)
class BloodGroupMasterServiceTest {
    @Mock private com.hms.security.AuthorizationService authorization;

    @Mock
    private BloodGroupMasterRepository repository;

    @InjectMocks
    private BloodGroupMasterService service;

    @Test
    void createPersistsEntityAndReturnsGeneratedIdentity() {
        when(repository.save(any(BloodGroupMaster.class))).thenAnswer(invocation -> {
            BloodGroupMaster entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        BloodGroupMasterResponse response = service.create(
                new BloodGroupMasterRequest("O+", "O Positive", "ACTIVE"));

        assertThat(response.id()).isNotNull();
        assertThat(response.code()).isEqualTo("O+");
        assertThat(response.name()).isEqualTo("O Positive");
        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    void getThrowsDomainNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("BLOOD_GROUP_MASTER_NOT_FOUND"));
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        when(repository.findByStatus(any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", 0, 20);

        verify(repository).findByStatus(any(String.class), any(Pageable.class));
    }
}
