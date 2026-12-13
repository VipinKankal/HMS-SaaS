package com.hms.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class AuthCookieSecurityConfigurationTest {

    @Test
    void developmentProfileKeepsLocalHttpCookiesCompatible() throws IOException {
        assertThat(cookieSecureSetting("application-dev.yml")).isFalse();
    }

    @Test
    void productionProfileEnablesSecureCookies() throws IOException {
        assertThat(cookieSecureSetting("application-prod.yml")).isTrue();
    }

    private static boolean cookieSecureSetting(String resourceName) throws IOException {
        var propertySource = new YamlPropertySourceLoader()
                .load(resourceName, new ClassPathResource(resourceName)).get(0);
        var environment = new MockEnvironment();
        environment.getPropertySources().addFirst(propertySource);
        return environment.getProperty("hms.security.auth-cookie-secure", Boolean.class, false);
    }
}
