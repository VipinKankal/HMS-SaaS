package com.hms.modules.user;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.modules.user.service.TotpService;
class TotpServiceTest {

    // RFC 6238 Appendix B shared secret (ASCII "12345678901234567890").
    private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    private final TotpService service = new TotpService();

    @Test
    void verifiesKnownRfc6238TestVectors() {
        assertThat(service.verify(SECRET, "287082", 59L)).isTrue();
        assertThat(service.verify(SECRET, "081804", 1111111109L)).isTrue();
        assertThat(service.verify(SECRET, "050471", 1111111111L)).isTrue();
        assertThat(service.verify(SECRET, "005924", 1234567890L)).isTrue();
        assertThat(service.verify(SECRET, "279037", 2000000000L)).isTrue();
    }

    @Test
    void acceptsOnlyWithinTheConfiguredDriftWindow() {
        assertThat(service.verify(SECRET, "287082", 59L)).isTrue();
        assertThat(service.verify(SECRET, "287082", 89L)).isTrue();
        assertThat(service.verify(SECRET, "287082", 149L)).isFalse();
    }

    @Test
    void rejectsWrongOrMalformedCodes() {
        assertThat(service.verify(SECRET, "000000", 59L)).isFalse();
        assertThat(service.verify(SECRET, "28708", 59L)).isFalse();
        assertThat(service.verify(SECRET, null, 59L)).isFalse();
        assertThat(service.verify(null, "287082", 59L)).isFalse();
    }

    @Test
    void generatesBase32SecretsAndProvisioningUri() {
        String secret = service.generateSecret();
        assertThat(secret).matches("[A-Z2-7]{32}");

        String uri = service.otpauthUri("HMS SaaS", "user@example.test", secret);
        assertThat(uri).startsWith("otpauth://totp/");
        assertThat(uri).contains("secret=" + secret);
        assertThat(uri).contains("issuer=HMS%20SaaS");
        assertThat(uri).contains("digits=6&period=30");
    }
}