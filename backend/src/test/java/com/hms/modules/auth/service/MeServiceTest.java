package com.hms.modules.auth.service;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.auth.dto.response.BranchSelectionResponse;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.modules.user.service.UserService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.security.JwtAccessTokenClaims;
import com.hms.security.JwtAccessTokenService;
import com.hms.security.ProductCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeServiceTest {

    @Mock private UserRepository users;
    @Mock private UserBranchRepository userBranches;
    @Mock private AccessContextService contexts;
    @Mock private JwtAccessTokenService tokens;
    @Mock private UserService credentials;
    @Mock private AuthorizationService authorization;
    @Mock private LoginAuditService audit;
    @Mock private RefreshTokenService refreshTokens;

    private MeService service;

    @BeforeEach
    void setUp() {
        service = new MeService(users, userBranches, contexts, tokens, credentials,
                authorization, audit, refreshTokens);
    }

    @Test
    void branchSelectionTokenUsesTheAuthenticatedActiveHospitalSession() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        String generation = "validated-generation";
        AuthenticatedUser identity = new AuthenticatedUser(userId, organizationId, null,
                Set.of("HOSPITAL_ADMIN"), Set.of("PATIENT_VIEW"), 4, ProductCode.HMS,
                sessionId, generation);
        User user = new User();
        user.setId(userId);
        user.setOrganizationId(organizationId);
        UserCredential credential = new UserCredential();
        credential.setTokenVersion(4);
        Branch branch = org.mockito.Mockito.mock(Branch.class);
        when(branch.getId()).thenReturn(branchId);
        when(branch.getName()).thenReturn("Main");
        when(branch.getCode()).thenReturn("MAIN");
        AccessContextService.UserAccessContext context = new AccessContextService.UserAccessContext(
                user, null, branchId, Set.of("HOSPITAL_ADMIN"), Set.of("PATIENT_VIEW"),
                List.of(branch), Set.of());

        when(userBranches.existsByUserIdAndBranchIdAndStatus(userId, branchId, "ACTIVE")).thenReturn(true);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(contexts.resolve(user, branchId)).thenReturn(context);
        when(refreshTokens.requireActiveGeneration(sessionId, userId, generation)).thenReturn(generation);
        when(credentials.credentialFor(userId)).thenReturn(credential);
        when(tokens.createAccessToken(any(JwtAccessTokenClaims.class))).thenReturn("branch-token");
        when(tokens.accessTokenLifetime()).thenReturn(Duration.ofMinutes(15));

        BranchSelectionResponse response = service.selectBranch(identity, branchId);

        ArgumentCaptor<JwtAccessTokenClaims> claims = ArgumentCaptor.forClass(JwtAccessTokenClaims.class);
        verify(tokens).createAccessToken(claims.capture());
        verify(refreshTokens).requireActiveGeneration(sessionId, userId, generation);
        assertThat(claims.getValue().sessionId()).isEqualTo(sessionId.toString());
        assertThat(claims.getValue().refreshGeneration()).isEqualTo(generation);
        assertThat(response.accessToken()).isEqualTo("branch-token");
        assertThat(response.id()).isEqualTo(branchId);
    }
}
