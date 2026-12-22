package com.hms.common.web;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class CookieHeaderSizeFilterTest {

    @Test
    void logsOnlyCookieHeaderSizeAndRecordsMetricAboveThreshold(CapturedOutput output) throws Exception {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        CookieHeaderSizeFilter filter = new CookieHeaderSizeFilter(10, meterRegistryProvider(registry));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("hospital.example.test");
        request.setAttribute(RequestIdFilter.REQUEST_ATTRIBUTE, "request-123");
        request.addHeader("Cookie", "first=secret-value");
        request.addHeader("Cookie", "second=another-secret");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(output)
                .contains("event=cookie_header_size_exceeded")
                .contains("requestId=request-123")
                .contains("host=hospital.example.test")
                .contains("thresholdBytes=10")
                .doesNotContain("secret-value", "another-secret");
        assertThat(registry.get(CookieHeaderSizeFilter.OVERSIZE_COOKIE_HEADER_METRIC)
                .counter().count()).isEqualTo(1);
    }

    @Test
    void doesNotWarnOrRecordMetricAtThreshold() throws Exception {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        CookieHeaderSizeFilter filter = new CookieHeaderSizeFilter(3, meterRegistryProvider(registry));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Cookie", "a=1");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(registry.find(CookieHeaderSizeFilter.OVERSIZE_COOKIE_HEADER_METRIC).counter())
                .isNull();
    }

    private static ObjectProvider<io.micrometer.core.instrument.MeterRegistry> meterRegistryProvider(
            SimpleMeterRegistry registry) {
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("meterRegistry", registry);
        return beanFactory.getBeanProvider(io.micrometer.core.instrument.MeterRegistry.class);
    }
}
