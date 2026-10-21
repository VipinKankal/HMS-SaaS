package com.hms.common.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Supplier;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.security.AuthorizationService;
/** Stores the response in the same transaction as the business mutation. */
@Service
public class IdempotencyService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final AuthorizationService authorization;

    public IdempotencyService(JdbcTemplate jdbc, ObjectMapper mapper, AuthorizationService authorization) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.authorization = authorization;
    }

    @Transactional
    public <T> T execute(String key, String operation, String permission, Object request, Class<T> responseType, Supplier<T> action) {
        authorization.requirePermission(permission);
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new BusinessValidationException("INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must contain 1 to 128 letters, digits, dots, underscores, colons or hyphens");
        }
        String scope = authorization.requireOrganizationId() + ":" + authorization.requireBranchId()
                + ":" + authorization.currentUserId() + ":" + operation;
        String hash = hash(serialize(request));
        jdbc.queryForObject("SELECT count(*) FROM pg_advisory_xact_lock(hashtextextended(?, 0))", Long.class, scope + ":" + key);
        var rows = jdbc.queryForList("SELECT request_hash, response_body FROM idempotency_records WHERE scope=? AND request_key=?", scope, key);
        if (!rows.isEmpty()) {
            if (!hash.equals(rows.getFirst().get("request_hash"))) {
                throw new ConflictException("IDEMPOTENCY_KEY_REUSED", "Idempotency-Key was already used for a different request");
            }
            try { return mapper.readValue((String) rows.getFirst().get("response_body"), responseType); }
            catch (JsonProcessingException exception) { throw new IllegalStateException("Stored idempotent response is invalid", exception); }
        }
        T response = action.get();
        jdbc.update("INSERT INTO idempotency_records(scope, request_key, request_hash, response_body) VALUES (?, ?, ?, ?)",
                scope, key, hash, serialize(response));
        return response;
    }

    /**
     * Idempotency for a platform operation which deliberately has no organization or branch yet.
     * The authenticated actor is part of the scope so one administrator can never replay another
     * administrator's result by choosing the same client key.
     */
    @Transactional
    public <T> T executePlatform(String key, String operation, java.util.UUID companyId,
                                 Object request, Class<T> responseType, Supplier<T> action) {
        authorization.requireRole("SUPER_ADMIN");
        if (companyId == null) throw new BusinessValidationException("COMPANY_REQUIRED", "A company is required");
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new BusinessValidationException("INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must contain 1 to 128 letters, digits, dots, underscores, colons or hyphens");
        }
        String scope = "PLATFORM:COMPANY:" + companyId + ":USER:" + authorization.currentUserId() + ":" + operation;
        String hash = hash(serialize(request));
        jdbc.queryForObject("SELECT count(*) FROM pg_advisory_xact_lock(hashtextextended(?, 0))", Long.class, scope + ":" + key);
        var rows = jdbc.queryForList("SELECT request_hash, response_body FROM idempotency_records WHERE scope=? AND request_key=?", scope, key);
        if (!rows.isEmpty()) {
            if (!hash.equals(rows.getFirst().get("request_hash"))) {
                throw new ConflictException("IDEMPOTENCY_KEY_REUSED", "Idempotency-Key was already used for a different request");
            }
            try { return mapper.readValue((String) rows.getFirst().get("response_body"), responseType); }
            catch (JsonProcessingException exception) { throw new IllegalStateException("Stored idempotent response is invalid", exception); }
        }
        T response = action.get();
        jdbc.update("INSERT INTO idempotency_records(scope, request_key, request_hash, response_body) VALUES (?, ?, ?, ?)",
                scope, key, hash, serialize(response));
        return response;
    }

    private String serialize(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot serialize idempotent operation", exception); }
    }

    private String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
