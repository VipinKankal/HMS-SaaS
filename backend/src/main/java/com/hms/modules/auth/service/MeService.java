package com.hms.modules.auth.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.auth.dto.response.AuthBranchSummary;
import com.hms.modules.auth.dto.response.BranchSelectionResponse;
import com.hms.modules.auth.dto.response.MeResponse;
import com.hms.common.exception.AuthorizationException;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.ProductCode;
/**
 * Current-user ("me") queries and branch selection.
 */
@Service
public class MeService {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final UserRepository userRepository;
    private final UserBranchRepository userBranchRepository;
    private final AccessContextService accessContextService;
    private final com.hms.security.JwtAccessTokenService tokens;
    private final com.hms.modules.user.service.UserService credentials;
    private final com.hms.security.AuthorizationService authorization;
    private final com.hms.modules.audit.service.LoginAuditService audit;
    private final RefreshTokenService refreshTokens;

    public MeService(UserRepository userRepository,
                     UserBranchRepository userBranchRepository,
                     AccessContextService accessContextService,
                     com.hms.security.JwtAccessTokenService tokens,
                     com.hms.modules.user.service.UserService credentials,
                     com.hms.security.AuthorizationService authorization,
                     com.hms.modules.audit.service.LoginAuditService audit,
                     RefreshTokenService refreshTokens) {
        this.userRepository = userRepository;
        this.userBranchRepository = userBranchRepository;
        this.accessContextService = accessContextService;
        this.tokens = tokens;
        this.credentials = credentials;
        this.authorization = authorization;
        this.audit = audit;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        AccessContextService.UserAccessContext context = currentContext(user);
        return new MeResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getMiddleName(),
                user.getLastName(),
                user.getPhone(),
                user.getEmployeeCode(),
                user.getStatus(),
                user.getOrganizationId(),
                context.branchId(),
                new ArrayList<>(context.roles()),
                new ArrayList<>(context.permissions()),
                new ArrayList<>(context.features()));
    }

    @Transactional(readOnly = true)
    public Set<String> permissions(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        return currentContext(user).permissions();
    }

    @Transactional(readOnly = true)
    public Set<String> features(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        return currentContext(user).features();
    }

    @Transactional(readOnly = true)
    public List<AuthBranchSummary> branches(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        return accessContextService.resolve(user).branches().stream()
                .map(branch -> new AuthBranchSummary(branch.getId(), branch.getName(), branch.getCode()))
                .toList();
    }

    @Transactional
    public BranchSelectionResponse selectBranch(AuthenticatedUser identity, UUID branchId) {
        UUID userId = identity.userId();
        boolean allowed = userBranchRepository.existsByUserIdAndBranchIdAndStatus(userId, branchId, STATUS_ACTIVE);
        if (!allowed) {
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "You do not have access to this branch");
        }
        User user = userRepository.findById(userId).orElseThrow();
        var context = accessContextService.resolve(user, branchId);
        var selected = context.branches().stream()
                .filter(branch -> branch.getId().equals(branchId))
                .map(branch -> new AuthBranchSummary(branch.getId(), branch.getName(), branch.getCode()))
                .findFirst()
                .orElseThrow(() -> new AuthorizationException("BRANCH_ACCESS_DENIED",
                        "You do not have access to this branch"));
        String orgId = user.getOrganizationId() == null ? null : user.getOrganizationId().toString();
        UUID sessionId = null;
        String refreshGeneration = null;
        if (user.getOrganizationId() != null) {
            sessionId = identity.sessionId();
            refreshGeneration = refreshTokens.requireActiveGeneration(
                    sessionId, userId, identity.refreshGeneration());
        }
        String token = tokens.createAccessToken(new com.hms.security.JwtAccessTokenClaims(
                userId.toString(), userId.toString(), orgId, branchId.toString(),
                List.copyOf(context.roles()), List.copyOf(context.permissions()),
                credentials.credentialFor(userId).getTokenVersion(),
                sessionId == null ? null : sessionId.toString(),
                user.getOrganizationId() == null ? null : ProductCode.HMS,
                refreshGeneration));
        audit.record(userId, user.getOrganizationId(), user.getEmail(), "BRANCH_SELECTED", true, null);
        return new BranchSelectionResponse(selected.id(), selected.name(), selected.code(), token, "Bearer",
                tokens.accessTokenLifetime().getSeconds());
    }

    private AccessContextService.UserAccessContext currentContext(User user) {
        UUID branchId = authorization.currentUserOptional().filter(identity -> identity.userId().equals(user.getId()))
                .map(value -> value.branchId()).orElse(null);
        return accessContextService.resolve(user, branchId);
    }
}
