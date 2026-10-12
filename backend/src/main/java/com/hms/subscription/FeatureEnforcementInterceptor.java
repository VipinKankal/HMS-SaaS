package com.hms.subscription;

import com.hms.common.security.AuthorizationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import java.util.Map;

/** Every HTTP operation in an optional module passes the branch entitlement gate. */
@Component
public class FeatureEnforcementInterceptor implements HandlerInterceptor {
    private static final Map<String, String> MODULE_FEATURES = Map.of(
            "com.hms.laboratory", "LAB_ENABLED",
            "com.hms.radiology", "RADIOLOGY_ENABLED",
            "com.hms.ipd", "IPD_ENABLED");
    private final SubscriptionFeatureService features;
    private final AuthorizationService authorization;

    public FeatureEnforcementInterceptor(SubscriptionFeatureService features, AuthorizationService authorization) {
        this.features = features;
        this.authorization = authorization;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method) {
            String feature = MODULE_FEATURES.get(method.getBeanType().getPackageName());
            if (feature != null) features.requireFeature(authorization.requireOrganizationId(), authorization.requireBranchId(), feature);
        }
        return true;
    }
}
