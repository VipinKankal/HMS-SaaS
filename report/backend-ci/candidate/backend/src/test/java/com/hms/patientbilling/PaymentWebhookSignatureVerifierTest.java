package com.hms.modules.patientbilling;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import static org.assertj.core.api.Assertions.*;

import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.patientbilling.security.PaymentWebhookSignatureVerifier;
class PaymentWebhookSignatureVerifierTest {
    private final String secret = "test-only-secret-with-at-least-32-bytes";
    private final Clock clock = Clock.fixed(Instant.ofEpochSecond(1800000000), ZoneOffset.UTC);
    private final PaymentWebhookSignatureVerifier verifier = new PaymentWebhookSignatureVerifier(secret, clock);
    private final byte[] body = "{\"status\":\"SUCCESS\"}".getBytes(StandardCharsets.UTF_8);

    private String sign(String timestamp) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(mac.doFinal(body));
    }

    @Test void acceptsAuthenticBodyAndRejectsTampering() throws Exception {
        String timestamp = "1800000000", signature = sign(timestamp);
        verifier.verify(body, timestamp, signature);
        assertThatThrownBy(() -> verifier.verify("{}".getBytes(StandardCharsets.UTF_8), timestamp, signature))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test void rejectsExpiredFutureMissingAndMalformedSignatures() throws Exception {
        for (String timestamp : new String[]{"1799999699", "1800000301"}) {
            String signature = sign(timestamp);
            assertThatThrownBy(() -> verifier.verify(body, timestamp, signature)).isInstanceOf(UnauthorizedException.class);
        }
        assertThatThrownBy(() -> verifier.verify(body, null, null)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> verifier.verify(body, "1800000000", "invalid")).isInstanceOf(UnauthorizedException.class);
    }

    @Test void rejectsUnconfiguredSecretsAndOversizedBodies() throws Exception {
        assertThatThrownBy(() -> new PaymentWebhookSignatureVerifier("", clock).verify(body, null, null))
                .isInstanceOf(ExternalServiceException.class);
        String signature = sign("1800000000");
        assertThatThrownBy(() -> verifier.verify(new byte[65537], "1800000000", signature))
                .isInstanceOf(UnauthorizedException.class);
    }
}
