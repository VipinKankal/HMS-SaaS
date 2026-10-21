package com.hms.modules.master;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import com.hms.common.response.PageResponse;
import com.hms.modules.master.dto.request.GenderMasterRequest;
import com.hms.modules.master.dto.response.GenderMasterResponse;
import com.hms.modules.master.entity.GenderMaster;
import com.hms.modules.master.repository.GenderMasterRepository;
import com.hms.modules.master.service.GenderMasterService;
@ExtendWith(MockitoExtension.class)
class GenderMasterServiceTest {
    @Mock private com.hms.security.AuthorizationService authorization;

    @Mock
    private GenderMasterRepository repository;

    @InjectMocks
    private GenderMasterService service;

    @Test
    void createPersistsEntityAndReturnsGeneratedIdentity() {
        when(repository.save(any(GenderMaster.class))).thenAnswer(invocation -> {
            GenderMaster entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        GenderMasterResponse response = service.create(
                new GenderMasterRequest("F", "Female", "ACTIVE"));

        assertThat(response.id()).isNotNull();
        assertThat(response.code()).isEqualTo("F");
        assertThat(response.name()).isEqualTo("Female");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void getThrowsDomainNotFoundWhenEntityMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("GENDER_MASTER_NOT_FOUND"));
    }

    @Test
    void updateMutatesExistingEntity() {
        UUID id = UUID.randomUUID();
        GenderMaster entity = new GenderMaster();
        entity.setId(id);
        entity.setCode("M");
        entity.setName("Male");
        when(repository.findById(id)).thenReturn(Optional.of(entity));
        when(repository.save(any(GenderMaster.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GenderMasterResponse response = service.update(id,
                new GenderMasterRequest("M", "Male Updated", "INACTIVE"));

        assertThat(response.code()).isEqualTo("M");
        assertThat(response.name()).isEqualTo("Male Updated");
        assertThat(response.status()).isEqualTo("INACTIVE");
    }

    @Test
    void listUsesStatusFilterWhenProvided() {
        when(repository.findByStatus(any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        PageResponse<GenderMasterResponse> response = service.list("ACTIVE", 0, 20);

        assertThat(response.content()).isEmpty();
        verify(repository).findByStatus(any(String.class), any(Pageable.class));
    }

    @Test
    void listWithoutStatusUsesUnfilteredPage() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list("  ", 0, 20);

        verify(repository).findAll(any(Pageable.class));
    }

    @Test
    void listClampsRequestedSizeToDocumentedMaximum() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, 0, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
        assertThat(captor.getValue().getPageNumber()).isZero();
    }

    @Test
    void listUsesDefaultSizeForNonPositiveInput() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, -3, 0);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getPageNumber()).isZero();
    }
}
