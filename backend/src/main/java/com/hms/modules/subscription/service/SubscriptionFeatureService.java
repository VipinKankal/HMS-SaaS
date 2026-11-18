package com.hms.modules.subscription.service;

import org.springframework.stereotype.Service;
import java.util.UUID;

/**
 * Subscription feature entitlements are not used to gate module access.
 */
@Service
public class SubscriptionFeatureService {

    public boolean isFeatureEnabled(UUID organizationId, String featureCode) {
        return true;
    }

    public boolean isFeatureEnabled(UUID organizationId, UUID branchId, String featureCode) {
        return true;
    }

    public void requireFeature(UUID organizationId, String featureCode) {
    }

    public void requireFeature(UUID organizationId, UUID branchId, String featureCode) {
    }
}
