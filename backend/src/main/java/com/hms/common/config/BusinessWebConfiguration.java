package com.hms.common.config;

import com.hms.subscription.FeatureEnforcementInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class BusinessWebConfiguration implements WebMvcConfigurer {
    private final FeatureEnforcementInterceptor features;
    public BusinessWebConfiguration(FeatureEnforcementInterceptor features) { this.features = features; }
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(features).addPathPatterns("/api/v1/**"); }
}
