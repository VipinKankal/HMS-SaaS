package com.hms.modules.subscription;

import com.hms.modules.subscription.service.SubscriptionFeatureService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class SubscriptionFeatureServiceTest {
    private final SubscriptionFeatureService service = new SubscriptionFeatureService();

    @Test
    void modulesAreAvailableWithoutPlanFeatureConfiguration() {
        assertThat(service.isFeatureEnabled(UUID.randomUUID(), UUID.randomUUID(), "LAB_ENABLED")).isTrue();
        assertThat(service.isFeatureEnabled(UUID.randomUUID(), "RADIOLOGY_ENABLED")).isTrue();
    }

    @Test
    void requireFeatureDoesNotRejectRequests() {
        assertThatCode(() -> service.requireFeature(UUID.randomUUID(), UUID.randomUUID(), "LAB_ENABLED"))
                .doesNotThrowAnyException();
    }
}
