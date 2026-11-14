package com.hms.modules.auth.service;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TenantUrlBuilderTest {
    @Test void rejectsUnsafeSchemesAndForeignAuthorities() {
        var b = new TenantUrlBuilder("https://{slug}.hms.com/login", "https://{slug}.hms.com/accept?token=__TOKEN__", "hms.com");
        for(String u : java.util.List.of("javascript:alert(1)", "https://city.evil.com/", "https://user@city.hms.com/", "https://city.hms.com/#fragment", "http://city.hms.com/"))
            assertThatThrownBy(() -> b.validateInvitationUrl(u)).isInstanceOf(IllegalArgumentException.class);
        assertThat(b.invitationUrl("city", "a&b", "HOSPITAL_OWNER")).contains("token=a%26b&type=owner");
    }
    @Test void permitsConfiguredLocalHttpButRejectsMismatchedDomainConfiguration() {
        var b = new TenantUrlBuilder("http://{slug}.localhost:5173/login", "http://{slug}.localhost:5173/accept?token=__TOKEN__", "localhost");
        assertThat(b.invitationUrl("city", "token", "HOSPITAL_OWNER")).startsWith("http://city.localhost:5173/");
        assertThatThrownBy(() -> new TenantUrlBuilder("https://{slug}.hms.com/login", "https://{slug}.evil.com/?token=__TOKEN__", "hms.com")).isInstanceOf(IllegalArgumentException.class);
    }
}
