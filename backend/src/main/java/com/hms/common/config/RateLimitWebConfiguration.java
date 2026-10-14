package com.hms.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.hms.common.ratelimit.RateLimitInterceptor;
import com.hms.common.ratelimit.RateLimitProperties;
/**
 * Registers the rate-limit interceptor for sensitive endpoints only (§62).
 * Additive to {@link BusinessWebConfiguration}; a disabled limiter is a pass-through.
 */
@Configuration
public class RateLimitWebConfiguration implements WebMvcConfigurer {

    private final RateLimitInterceptor interceptor;
    private final RateLimitProperties properties;

    public RateLimitWebConfiguration(RateLimitInterceptor interceptor, RateLimitProperties properties) {
        this.interceptor = interceptor;
        this.properties = properties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        String[] patterns = properties.effectiveRoutes().stream()
                .map(value -> value.getPattern())
                .toArray(String[]::new);
        registry.addInterceptor(interceptor).addPathPatterns(patterns);
    }
}