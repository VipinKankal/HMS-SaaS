package com.hms.modules.patientbilling.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;

import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.UnauthorizedException;
/** Verifies the configured gateway adapter's signed, time-bounded callback envelope. */
@Component
public class PaymentWebhookSignatureVerifier {
    private final byte[] secret;
    private final Clock clock;
    @Autowired
    public PaymentWebhookSignatureVerifier(@Value("${hms.payment.webhook-secret:}") String secret) {
        this(secret, Clock.systemUTC());
    }
    public PaymentWebhookSignatureVerifier(String secret, Clock clock) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    public void verify(byte[] body, String timestamp, String signature) {
        if (secret.length < 32) throw new ExternalServiceException("PAYMENT_WEBHOOK_UNCONFIGURED", "Payment callbacks are not configured");
        if (body == null || body.length > 65536 || timestamp == null || !timestamp.matches("[0-9]{1,12}")
                || signature == null || !signature.matches("[0-9a-fA-F]{64}")) throw invalid();
        long supplied = Long.parseLong(timestamp), now = clock.instant().getEpochSecond();
        if (supplied < now - 300 || supplied > now + 300) throw invalid();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            if (!MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(signature))) throw invalid();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Webhook signature verification is unavailable", exception);
        }
    }
    private static UnauthorizedException invalid() { return new UnauthorizedException("WEBHOOK_SIGNATURE_INVALID", "Invalid payment callback signature"); }
}
