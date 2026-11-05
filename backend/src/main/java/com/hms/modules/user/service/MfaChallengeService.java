package com.hms.modules.user.service;

import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.user.entity.AuthMfaChallenge;
import com.hms.modules.user.repository.AuthMfaChallengeRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaChallengeService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration LIFETIME = Duration.ofMinutes(5);
    private static final int MAX_ATTEMPTS = 5;
    private final AuthMfaChallengeRepository repository;

    public MfaChallengeService(AuthMfaChallengeRepository repository) { this.repository = repository; }

    @Transactional
    public IssuedChallenge create(UUID userId) {
        Instant now = Instant.now();
        repository.invalidateActiveForUser(userId, now);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AuthMfaChallenge challenge = new AuthMfaChallenge();
        challenge.setUserId(userId);
        challenge.setChallengeHash(hash(raw));
        challenge.setChallengeType("SUPER_ADMIN_LOGIN");
        challenge.setExpiresAt(now.plus(LIFETIME));
        challenge.setCreatedAt(now);
        repository.save(challenge);
        return new IssuedChallenge(raw, challenge.getExpiresAt());
    }

    @Transactional
    public AuthMfaChallenge requireActive(String rawChallenge) {
        AuthMfaChallenge challenge = repository.findByChallengeHashForUpdate(hash(rawChallenge))
                .orElseThrow(MfaChallengeService::invalid);
        Instant now = Instant.now();
        if (challenge.getConsumedAt() != null || challenge.getInvalidatedAt() != null
                || !challenge.getExpiresAt().isAfter(now) || challenge.getFailedAttempts() >= MAX_ATTEMPTS) {
            throw invalid();
        }
        return challenge;
    }

    public void registerFailure(AuthMfaChallenge challenge) {
        challenge.setFailedAttempts(challenge.getFailedAttempts() + 1);
        repository.save(challenge);
    }

    public void consume(AuthMfaChallenge challenge) {
        challenge.setConsumedAt(Instant.now());
        repository.save(challenge);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to hash MFA challenge", exception);
        }
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException("AUTH_MFA_CHALLENGE_INVALID", "MFA challenge is invalid or expired");
    }

    public record IssuedChallenge(String value, Instant expiresAt) {
        @Override public String toString() { return "IssuedChallenge[redacted]"; }
    }
}
