package com.hms.roles.superadmin.plans;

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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.roles.superadmin.plans.dto.PlanFeatureResponse;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.entity.PlanFeature;
import com.hms.roles.superadmin.plans.dto.PlanFeatureEntry;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.roles.superadmin.plans.service.PlanFeatureService;
@ExtendWith(MockitoExtension.class)
class PlanFeatureServiceTest {
    @Mock private com.hms.security.PlatformAccessService access;

    @Mock
    private PlanRepository planRepository;

    @Mock
    private PlanFeatureRepository planFeatureRepository;

    @Mock
    private FeatureRepository featureRepository;

    @InjectMocks
    private PlanFeatureService service;

    @Test
    void listReturnsMappedPlanFeatures() {
        UUID planId = UUID.randomUUID();
        Feature feature = new Feature();
        feature.setCode("LAB_ENABLED");
        feature.setName("Lab enabled");
        PlanFeature planFeature = new PlanFeature();
        planFeature.setFeature(feature);
        planFeature.setEnabled(true);
        planFeature.setLimitsJson("{\"maxTests\":100}");

        when(planRepository.findById(planId)).thenReturn(Optional.of(new Plan()));
        when(planFeatureRepository.findByPlanId(planId)).thenReturn(List.of(planFeature));

        List<PlanFeatureResponse> responses = service.list(planId);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).featureCode()).isEqualTo("LAB_ENABLED");
        assertThat(responses.get(0).featureName()).isEqualTo("Lab enabled");
        assertThat(responses.get(0).enabled()).isTrue();
        assertThat(responses.get(0).limitsJson()).contains("maxTests");
    }

    @Test
    void replacePersistsEntriesWithoutDeletingTheWholeSet() {
        UUID planId = UUID.randomUUID();
        Feature feature = new Feature();
        feature.setCode("LAB_ENABLED");
        feature.setName("Lab enabled");

        when(planRepository.findById(planId)).thenReturn(Optional.of(new Plan()));
        when(featureRepository.findByCode("LAB_ENABLED")).thenReturn(Optional.of(feature));
        when(planFeatureRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<PlanFeatureResponse> responses = service.replace(planId,
                List.of(new PlanFeatureEntry(null, "LAB_ENABLED", true,
                        "{\"maxTests\":100}")));

        verify(planFeatureRepository).findByPlanId(planId);
        verify(planFeatureRepository, never()).deleteByPlanId(planId);
        verify(planFeatureRepository).saveAll(anyList());
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).featureCode()).isEqualTo("LAB_ENABLED");
        assertThat(responses.get(0).enabled()).isTrue();
    }

    @Test
    void replaceWithUnknownFeatureCodeThrowsBusinessValidation() {
        UUID planId = UUID.randomUUID();
        when(planRepository.findById(planId)).thenReturn(Optional.of(new Plan()));
        when(featureRepository.findByCode("UNKNOWN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replace(planId,
                List.of(new PlanFeatureEntry(null, "UNKNOWN", true, null))))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("FEATURE_NOT_FOUND"));
    }

    @Test
    void replaceEntryWithoutFeatureReferenceThrowsBusinessValidation() {
        UUID planId = UUID.randomUUID();
        when(planRepository.findById(planId)).thenReturn(Optional.of(new Plan()));

        assertThatThrownBy(() -> service.replace(planId,
                List.of(new PlanFeatureEntry(null, null, true, null))))
                .isInstanceOf(BusinessValidationException.class)
                .satisfies(exception -> assertThat(((BusinessValidationException) exception).getCode())
                        .isEqualTo("FEATURE_REFERENCE_REQUIRED"));
    }

    @Test
    void listThrowsResourceNotFoundWhenPlanMissing() {
        UUID planId = UUID.randomUUID();
        when(planRepository.findById(planId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(planId))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(exception -> assertThat(((ResourceNotFoundException) exception).getCode())
                        .isEqualTo("PLAN_NOT_FOUND"));
    }
}
