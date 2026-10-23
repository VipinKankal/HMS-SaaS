package com.hms.roles.superadmin.features;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.roles.superadmin.features.dto.FeatureRequest;
import com.hms.roles.superadmin.features.dto.FeatureResponse;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.features.service.FeatureService;
@ExtendWith(MockitoExtension.class)
class FeatureServiceTest {
    @Mock private com.hms.security.PlatformAccessService access;

    @Mock
    private FeatureRepository repository;

    @InjectMocks
    private FeatureService service;

    @Test
    void createPersistsFeatureAndDefaultsStatusToActive() throws Exception {
        UUID id = UUID.randomUUID();
        when(repository.findByCode("LAB_ENABLED")).thenReturn(Optional.empty());
        when(repository.save(any(Feature.class))).thenAnswer(invocation -> {
            Feature entity = invocation.getArgument(0);
            setField(entity, "id", id);
            return entity;
        });

        FeatureResponse response = service.create(new FeatureRequest(
                "LAB_ENABLED", "Lab enabled", "Enables the lab module", "LAB", null));

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.code()).isEqualTo("LAB_ENABLED");
        assertThat(response.name()).isEqualTo("Lab enabled");
        assertThat(response.category()).isEqualTo("LAB");
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(repository).save(any(Feature.class));
    }

    @Test
    void createThrowsConflictWhenCodeAlreadyExists() {
        when(repository.findByCode("LAB_ENABLED")).thenReturn(Optional.of(new Feature()));

        assertThatThrownBy(() -> service.create(new FeatureRequest(
                "LAB_ENABLED", "Lab enabled", null, "LAB", "ACTIVE")))
                .isInstanceOf(ConflictException.class)
                .satisfies(exception -> assertThat(((ConflictException) exception).getCode())
                        .isEqualTo("FEATURE_CODE_DUPLICATE"));
    }

    @Test
    void getThrowsResourceNotFoundWhenFeatureMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("FEATURE_NOT_FOUND"));
    }

    @Test
    void listUsesStatusAndCategoryFilterWhenProvided() {
        when(repository.findByStatusAndCategory(eq("ACTIVE"), eq("LAB"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list("ACTIVE", "LAB", 0, 20);

        verify(repository).findByStatusAndCategory(eq("ACTIVE"), eq("LAB"), any(Pageable.class));
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}