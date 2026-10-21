package com.hms.modules.subscription.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import java.util.Map;

import com.hms.security.AuthorizationService;
import com.hms.modules.subscription.service.SubscriptionFeatureService;
/** Every HTTP operation in an optional module passes the branch entitlement gate. */
@Component
public class FeatureEnforcementInterceptor implements HandlerInterceptor {
    private static final Map<String, String> MODULE_FEATURES = Map.of(
            "com.hms.modules.laboratory", "LAB_ENABLED",
            "com.hms.modules.radiology", "RADIOLOGY_ENABLED",
            "com.hms.modules.ipd", "IPD_ENABLED");
    private final SubscriptionFeatureService features;
    private final AuthorizationService authorization;

    public FeatureEnforcementInterceptor(SubscriptionFeatureService features, AuthorizationService authorization) {
        this.features = features;
        this.authorization = authorization;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method) {
            String packageName = method.getBeanType().getPackageName();
            for (Map.Entry<String, String> module : MODULE_FEATURES.entrySet()) {
                String modulePackage = module.getKey();
                if (packageName.equals(modulePackage) || packageName.startsWith(modulePackage + ".")) {
                    features.requireFeature(authorization.requireOrganizationId(), authorization.requireBranchId(), module.getValue());
                    break;
                }
            }
        }
        return true;
    }
}
