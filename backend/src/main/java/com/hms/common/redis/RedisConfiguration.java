package com.hms.common.redis;

import com.hms.common.ratelimit.InMemoryRateLimiter;
import com.hms.common.ratelimit.RateLimiter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Rate-limit backend selection (§57, §62). When {@code hms.redis.enabled=true} the shared
 * {@link RateLimiter} is backed by {@link RedisRateLimiter}; otherwise the in-memory
 * implementation is used. Exactly one {@link RateLimiter} bean always exists so the
 * rate-limit interceptor keeps working in every profile.
 */
@Configuration
public class RedisConfiguration {

    @Bean
    @ConditionalOnProperty(name = "hms.redis.enabled", havingValue = "true")
    HmsRedisClient hmsRedisClient(RedisProperties properties) {
        return new HmsRedisClient(properties);
    }

    @Bean
    @ConditionalOnProperty(name = "hms.redis.enabled", havingValue = "true")
    RateLimiter redisRateLimiter(HmsRedisClient client) {
        return new RedisRateLimiter(client, "hms:ratelimit:");
    }

    @Bean
    @ConditionalOnMissingBean(RateLimiter.class)
    RateLimiter inMemoryRateLimiter() {
        return new InMemoryRateLimiter();
    }
}