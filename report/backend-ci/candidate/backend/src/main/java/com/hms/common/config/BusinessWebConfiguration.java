package com.hms.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.hms.modules.subscription.config.FeatureEnforcementInterceptor;
@Configuration
public class BusinessWebConfiguration implements WebMvcConfigurer {
    private final FeatureEnforcementInterceptor features;
    public BusinessWebConfiguration(FeatureEnforcementInterceptor features) { this.features = features; }
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(features).addPathPatterns("/api/v1/**"); }
    @Override public void addCorsMappings(CorsRegistry registry) {
    }
}
