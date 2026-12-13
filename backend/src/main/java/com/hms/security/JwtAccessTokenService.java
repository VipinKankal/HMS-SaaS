package com.hms.security;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class JwtAccessTokenService {

    public static final Duration DEFAULT_ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);

    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final Duration accessTokenLifetime;

    @Autowired
    public JwtAccessTokenService(JwtEncoder jwtEncoder,
                                 @Value("${hms.security.access-token-ttl-minutes:15}") long accessTokenTtlMinutes) {
        this(jwtEncoder, Clock.systemUTC(), Duration.ofMinutes(accessTokenTtlMinutes));
    }

    JwtAccessTokenService(JwtEncoder jwtEncoder, Clock clock) {
        this(jwtEncoder, clock, DEFAULT_ACCESS_TOKEN_LIFETIME);
    }

    JwtAccessTokenService(JwtEncoder jwtEncoder, Clock clock, Duration accessTokenLifetime) {
        if (accessTokenLifetime == null || accessTokenLifetime.isZero() || accessTokenLifetime.isNegative()) {
            throw new IllegalArgumentException("access token lifetime must be positive");
        }
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.accessTokenLifetime = accessTokenLifetime;
    }

    public Duration accessTokenLifetime() {
        return accessTokenLifetime;
    }

    public String createAccessToken(JwtAccessTokenClaims identity) {
        Instant issuedAt = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(identity.subject())
                .claim("userId", identity.userId())
                .claim("roles", identity.roles())
                .claim("permissions", identity.permissions())
                .claim("tokenVersion", identity.tokenVersion())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(accessTokenLifetime))
                .id(UUID.randomUUID().toString());
        if (identity.productCode() != null) {
            claims.claim("productCode", identity.productCode().name());
        }
        if (identity.sessionId() != null && !identity.sessionId().isBlank()) {
            claims.claim("sessionId", identity.sessionId());
        }
        if (identity.refreshGeneration() != null && !identity.refreshGeneration().isBlank()) {
            claims.claim("refreshGeneration", identity.refreshGeneration());
        }
        if (identity.organizationId() != null && !identity.organizationId().isBlank()) {
            claims.claim("organizationId", identity.organizationId());
        }
        if (identity.branchId() != null && !identity.branchId().isBlank()) {
            claims.claim("branchId", identity.branchId());
        }

        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build())).getTokenValue();
    }
}
