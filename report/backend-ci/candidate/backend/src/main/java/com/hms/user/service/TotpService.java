package com.hms.modules.user.service;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.time.Instant;

/**
 * RFC 6238 TOTP (HMAC-SHA1, 6 digits, 30-second step) and RFC 4648 base32 secret
 * encoding, implemented with the JDK only (spec 74). Verification accepts a ±1 step
 * window to tolerate modest clock skew.
 */
@Component
public class TotpService {

    private static final String HMAC_ALGORITHM = "HmacSHA1";
    private static final int SECRET_BYTES = 20;
    private static final int STEP_SECONDS = 30;
    private static final int DIGITS = 6;
    private static final int WINDOW = 1;
    private static final int[] DIGITS_POWER = {1, 10, 100, 1_000, 10_000, 100_000, 1_000_000};
    private static final char[] BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    public String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTES];
        RANDOM.nextBytes(bytes);
        return base32Encode(bytes);
    }

    public String otpauthUri(String issuer, String accountName, String secret) {
        String label = urlEncode(issuer) + ":" + urlEncode(accountName);
        return "otpauth://totp/" + label
                + "?secret=" + secret
                + "&issuer=" + urlEncode(issuer)
                + "&algorithm=SHA1&digits=" + DIGITS + "&period=" + STEP_SECONDS;
    }

    public boolean verify(String base32Secret, String code, long epochSecond) {
        if (base32Secret == null || code == null || code.length() != DIGITS) {
            return false;
        }
        byte[] key = base32Decode(base32Secret);
        long counter = epochSecond / STEP_SECONDS;
        for (int offset = -WINDOW; offset <= WINDOW; offset++) {
            if (constantTimeEquals(code, generateCode(key, counter + offset))) {
                return true;
            }
        }
        return false;
    }

    public boolean verify(String base32Secret, String code) {
        return verify(base32Secret, code, Instant.now().getEpochSecond());
    }

    /**
     * Verifies a TOTP code and returns the counter that was used for verification.
     * Returns the counter if verification succeeds, or null if verification fails.
     * This enables replay protection by tracking the last accepted counter.
     */
    public Long verifyAndGetCounter(String base32Secret, String code) {
        return verifyAndGetCounter(base32Secret, code, Instant.now().getEpochSecond());
    }

    public Long verifyAndGetCounter(String base32Secret, String code, long epochSecond) {
        if (base32Secret == null || code == null || code.length() != DIGITS) {
            return null;
        }
        byte[] key = base32Decode(base32Secret);
        long counter = epochSecond / STEP_SECONDS;
        for (int offset = -WINDOW; offset <= WINDOW; offset++) {
            long candidateCounter = counter + offset;
            if (constantTimeEquals(code, generateCode(key, candidateCounter))) {
                return candidateCounter;
            }
        }
        return null;
    }

    private String generateCode(byte[] key, long counter) {
        try {
            byte[] data = ByteBuffer.allocate(8).putLong(counter).array();
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            byte[] hash = mac.doFinal(data);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % DIGITS_POWER[DIGITS];
            return String.format("%0" + DIGITS + "d", otp);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to compute TOTP code", exception);
        }
    }

    private static String base32Encode(byte[] data) {
        StringBuilder result = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                result.append(BASE32[(buffer >> (bitsLeft - 5)) & 0x1F]);
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            result.append(BASE32[(buffer << (5 - bitsLeft)) & 0x1F]);
        }
        return result.toString();
    }

    private static byte[] base32Decode(String encoded) {
        String normalized = encoded.trim().replace("=", "").toUpperCase(java.util.Locale.ROOT);
        int buffer = 0;
        int bitsLeft = 0;
        byte[] output = new byte[normalized.length() * 5 / 8];
        int index = 0;
        for (int i = 0; i < normalized.length(); i++) {
            int value = indexOf(normalized.charAt(i));
            if (value < 0) {
                throw new IllegalArgumentException("Invalid base32 character");
            }
            buffer = (buffer << 5) | value;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                output[index++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return output;
    }

    private static int indexOf(char character) {
        for (int i = 0; i < BASE32.length; i++) {
            if (BASE32[i] == character) {
                return i;
            }
        }
        return -1;
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected.length() != actual.length()) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < expected.length(); i++) {
            result |= expected.charAt(i) ^ actual.charAt(i);
        }
        return result == 0;
    }

    private static String urlEncode(String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
    }
}