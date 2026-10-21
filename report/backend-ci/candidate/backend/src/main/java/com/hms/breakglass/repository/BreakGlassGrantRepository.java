package com.hms.breakglass.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.breakglass.BreakGlassScope;
import com.hms.breakglass.entity.BreakGlassGrant;
public interface BreakGlassGrantRepository extends JpaRepository<BreakGlassGrant, UUID> {

    List<BreakGlassGrant> findByUserIdAndScopeAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(
            UUID userId, BreakGlassScope scope, Instant now);

    List<BreakGlassGrant> findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByGrantedAtDesc(
            UUID userId, Instant now);
}