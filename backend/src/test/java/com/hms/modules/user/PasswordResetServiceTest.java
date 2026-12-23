package com.hms.modules.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.request.ResetPasswordRequest;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.user.entity.PasswordResetToken;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.PasswordResetTokenRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.service.PasswordResetService;
import com.hms.modules.user.service.RefreshTokenService;
import com.hms.modules.user.service.UserService;
@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final String RESET_URL_TEMPLATE =
            "https://app.hms-saas.local/reset-password?token=__TOKEN__";

    @Mock private PasswordResetTokenRepository tokens;
    @Mock private UserRepository users;
    @Mock private UserCredentialRepository credentials;
    @Mock private UserService userService;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private LoginAuditService loginAuditService;
    @Mock private NotificationEventPublisher publisher;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(tokens, users, credentials, userService,
                refreshTokenService, loginAuditService, publisher, 30, RESET_URL_TEMPLATE);
    }

    @Test
    void unknownEmailStoresNoTokenAndRecordsFailureWithoutDistinguishableResponse() {
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull("nobody@example.test"))
        .thenReturn(List.of());

        service.requestReset(null, "nobody@example.test");

        verify(users).findTop2ByEmailIgnoreCaseAndOrganizationIdIsNull("nobody@example.test");
        verify(users, never()).findTop2ByEmailIgnoreCase("nobody@example.test");
        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(isNull(), isNull(), eq("nobody@example.test"),
                eq("PASSWORD_RESET_REQUEST"), eq(false), eq("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void hospitalOtpNormalizesEmailAndCreatesChallengeForActiveCredential() {
        UUID organizationId = UUID.randomUUID();
        User user = activeUser("owner@example.test");
        user.setOrganizationId(organizationId);
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("owner@example.test", organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(user.getId())).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.empty());

        service.requestHospitalOtp(organizationId, "  OWNER@Example.Test ");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokens).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getOtpHash()).isNotBlank();
        assertThat(tokenCaptor.getValue().getOtpExpiresAt()).isAfter(Instant.now());
        verify(publisher).publish(any(NotificationEvent.class));
        verify(loginAuditService).record(eq(user.getId()), eq(organizationId), eq("owner@example.test"),
                eq("PASSWORD_RESET_OTP_REQUEST"), eq(true), isNull());
    }

    @Test
    void hospitalOtpDoesNotRevealMissingCredentialsAndAuditsTheAccount() {
        UUID organizationId = UUID.randomUUID();
        User user = activeUser("staff@example.test");
        user.setOrganizationId(organizationId);
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("staff@example.test", organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(user.getId())).thenReturn(Optional.empty());

        service.requestHospitalOtp(organizationId, user.getEmail());

        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(eq(user.getId()), eq(organizationId), eq(user.getEmail()),
                eq("PASSWORD_RESET_OTP_REQUEST"), eq(false), eq("CREDENTIAL_NOT_FOUND"));
    }

    @Test
    void hospitalOtpDoesNotRevealPendingOrDisabledAccountsAndAuditsThem() {
        UUID organizationId = UUID.randomUUID();
        User pending = activeUser("pending@example.test");
        pending.setOrganizationId(organizationId);
        pending.setAccountStatus("PENDING_ACTIVATION");
        User disabled = activeUser("disabled@example.test");
        disabled.setOrganizationId(organizationId);
        disabled.setAccountStatus("DISABLED");
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId(pending.getEmail(), organizationId))
                .thenReturn(List.of(pending));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId(disabled.getEmail(), organizationId))
                .thenReturn(List.of(disabled));
        when(users.findByIdForUpdate(pending.getId())).thenReturn(Optional.of(pending));
        when(users.findByIdForUpdate(disabled.getId())).thenReturn(Optional.of(disabled));

        service.requestHospitalOtp(organizationId, pending.getEmail());
        service.requestHospitalOtp(organizationId, disabled.getEmail());

        verify(credentials, never()).findByUserIdForUpdate(any());
        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(eq(pending.getId()), eq(organizationId), eq(pending.getEmail()),
                eq("PASSWORD_RESET_OTP_REQUEST"), eq(false), eq("ACCOUNT_PENDING_ACTIVATION"));
        verify(loginAuditService).record(eq(disabled.getId()), eq(organizationId), eq(disabled.getEmail()),
                eq("PASSWORD_RESET_OTP_REQUEST"), eq(false), eq("ACCOUNT_DISABLED"));
    }

    @Test
    void hospitalOtpDoesNotRevealInactiveEmploymentAndAuditsIt() {
        UUID organizationId = UUID.randomUUID();
        User user = activeUser("inactive@example.test");
        user.setOrganizationId(organizationId);
        user.setStatus("INACTIVE");
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId(user.getEmail(), organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        service.requestHospitalOtp(organizationId, user.getEmail());

        verify(credentials, never()).findByUserIdForUpdate(any());
        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(eq(user.getId()), eq(organizationId), eq(user.getEmail()),
                eq("PASSWORD_RESET_OTP_REQUEST"), eq(false), eq("EMPLOYMENT_INACTIVE"));
    }

    @Test
    void hospitalOtpDoesNotCrossTenantWhenEmailExistsInAnotherOrganization() {
        UUID accountOrganization = UUID.randomUUID();
        UUID requestOrganization = UUID.randomUUID();
        User user = activeUser("shared@example.test");
        user.setOrganizationId(accountOrganization);
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId(user.getEmail(), requestOrganization))
                .thenReturn(List.of());

        service.requestHospitalOtp(requestOrganization, user.getEmail());

        verify(users).findTop2ByEmailIgnoreCaseAndOrganizationId(user.getEmail(), requestOrganization);
        verify(users, never()).findTop2ByEmailIgnoreCase(user.getEmail());
        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(isNull(), eq(requestOrganization), eq(user.getEmail()),
                eq("PASSWORD_RESET_OTP_REQUEST"), eq(false), eq("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void hospitalOtpCooldownDoesNotCreateAnotherChallengeOrSendAnotherEmail() {
        UUID organizationId = UUID.randomUUID();
        User user = activeUser("owner@example.test");
        user.setOrganizationId(organizationId);
        PasswordResetToken previous = resetToken(user.getId(), "unused", Instant.now().plusSeconds(600));
        previous.setOtpHash("hashed-otp");
        previous.setLastSentAt(Instant.now().minusSeconds(30));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId(user.getEmail(), organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(user.getId())).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.of(previous));

        service.requestHospitalOtp(organizationId, user.getEmail());

        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
    }

    @Test
    void hospitalPasswordResetRejectsNonActiveAccountStatus() {
        UUID organizationId = UUID.randomUUID();
        User user = activeUser("pending@example.test");
        user.setOrganizationId(organizationId);
        user.setAccountStatus("PENDING_ACTIVATION");
        String rawToken = "verified-reset-token";
        PasswordResetToken challenge = resetToken(user.getId(), sha256Hex(rawToken), Instant.now().plusSeconds(600));
        challenge.setVerifiedAt(Instant.now());
        when(tokens.findByTokenHash(sha256Hex(rawToken))).thenReturn(Optional.of(challenge));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(user.getId())).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findByTokenHashForUpdate(sha256Hex(rawToken))).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.resetHospitalPassword(
                organizationId, new ResetPasswordRequest(rawToken, "Changed-pass-12345!")))
                .isInstanceOf(BusinessValidationException.class);

        verify(userService, never()).setPassword(any(), any(), anyBoolean());
        verify(refreshTokenService, never()).revokeAllHospitalCanonical(any());
    }

    @Test
    void ambiguousEmailNeverResetsEitherAccount() {
        User first = activeUser("one@example.test");
        User second = activeUser("two@example.test");
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("shared@example.test", first.getOrganizationId()))
                .thenReturn(List.of(first, second));

        service.requestReset(first.getOrganizationId(), "shared@example.test");

        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(isNull(), isNull(), eq("shared@example.test"),
                eq("PASSWORD_RESET_REQUEST"), eq(false), eq("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void inactiveAccountNeverReceivesAResetLink() {
        User user = activeUser("locked@example.test");
        user.setStatus("INACTIVE");
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("locked@example.test", user.getOrganizationId()))
                .thenReturn(List.of(user));

        service.requestReset(user.getOrganizationId(), "locked@example.test");

        verify(tokens, never()).save(any());
        verify(publisher, never()).publish(any());
        verify(loginAuditService).record(eq(user.getId()), eq(user.getOrganizationId()),
                eq("locked@example.test"), eq("PASSWORD_RESET_REQUEST"), eq(false), eq("ACCOUNT_INACTIVE"));
    }

    @Test
    void requestResetStoresOnlyTheHashAndPublishesADeliverableOneTimeLink() {
        User user = activeUser("user@example.test");
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("user@example.test", user.getOrganizationId()))
                .thenReturn(List.of(user));

        service.requestReset(user.getOrganizationId(), "user@example.test");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokens).save(tokenCaptor.capture());
        ArgumentCaptor<NotificationEvent> eventCaptor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(publisher).publish(eventCaptor.capture());

        PasswordResetToken stored = tokenCaptor.getValue();
        NotificationEvent event = eventCaptor.getValue();
        assertThat(stored.getUserId()).isEqualTo(user.getId());
        assertThat(stored.getExpiresAt()).isAfter(Instant.now());
        assertThat(stored.getConsumedAt()).isNull();
        assertThat(stored.getTokenHash()).hasSize(64);

        String resetUrl = (String) event.templateParams().get("resetUrl");
        String rawToken = resetUrl.substring(resetUrl.indexOf("token=") + "token=".length());
        assertThat(stored.getTokenHash()).isEqualTo(sha256Hex(rawToken));

        assertThat(event.channel()).isEqualTo("EMAIL");
        assertThat(event.templateCode()).isEqualTo("PASSWORD_RESET");
        assertThat(event.recipient()).isEqualTo("user@example.test");
        assertThat(event.organizationId()).isEqualTo(user.getOrganizationId());
        assertThat(event.userId()).isEqualTo(user.getId());
        verify(loginAuditService).record(eq(user.getId()), eq(user.getOrganizationId()),
                eq("user@example.test"), eq("PASSWORD_RESET_REQUEST"), eq(true), isNull());
    }

    @Test
    void resetPasswordRotatesCredentialRevokesSessionsAndConsumesTheToken() {
        UUID userId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        String rawUrlToken = "u5E3x_9-a1B2"; // base64url shape as issued
        PasswordResetToken stored = resetToken(userId, sha256Hex(rawUrlToken), Instant.now().plusSeconds(600));
        stubResetToken(rawUrlToken, stored, user);

        service.resetPassword(new ResetPasswordRequest(rawUrlToken, "Changed-pass-12345!"));

        verify(userService).setPassword(userId, "Changed-pass-12345!", false);
        verify(refreshTokenService).revokeAllForPasswordResetInIdOrder(userId);
        assertThat(stored.getConsumedAt()).isNotNull();
        verify(tokens).save(stored);
        verify(loginAuditService).record(eq(userId), eq(user.getOrganizationId()),
                eq("user@example.test"), eq("PASSWORD_RESET"), eq(true), isNull());
    }

    @Test
    void resetPasswordLocksUserCredentialChallengeAndSessionsInCanonicalOrder() {
        UUID userId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        String rawUrlToken = "ordered-reset-token";
        PasswordResetToken stored = resetToken(userId, sha256Hex(rawUrlToken), Instant.now().plusSeconds(600));
        stubResetToken(rawUrlToken, stored, user);

        service.resetPassword(new ResetPasswordRequest(rawUrlToken, "Changed-pass-12345!"));

        var lockOrder = inOrder(tokens, users, credentials, userService, refreshTokenService, loginAuditService);
        lockOrder.verify(tokens).findByTokenHash(sha256Hex(rawUrlToken));
        lockOrder.verify(users).findByIdForUpdate(userId);
        lockOrder.verify(credentials).findByUserIdForUpdate(userId);
        lockOrder.verify(tokens).findByTokenHashForUpdate(sha256Hex(rawUrlToken));
        lockOrder.verify(userService).setPassword(userId, "Changed-pass-12345!", false);
        lockOrder.verify(refreshTokenService).revokeAllForPasswordResetInIdOrder(userId);
        lockOrder.verify(tokens).save(stored);
        lockOrder.verify(loginAuditService).record(userId, user.getOrganizationId(), user.getEmail(),
                "PASSWORD_RESET", true, null);
    }

    @Test
    void expiredTokenIsRejectedWithoutSideEffects() {
        User user = activeUser("user@example.test");
        String rawUrlToken = "expired-token";
        PasswordResetToken stored = resetToken(user.getId(), sha256Hex(rawUrlToken), Instant.now().minusSeconds(60));
        stubResetToken(rawUrlToken, stored, user);

        assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest(rawUrlToken, "Changed-pass-12345!")))
                .isInstanceOf(BusinessValidationException.class);

        verify(userService, never()).setPassword(any(), any(), anyBoolean());
        verify(refreshTokenService, never()).revokeAllForPasswordResetInIdOrder(any());
        verify(tokens, never()).save(any());
    }

    @Test
    void consumedTokenIsRejectedWithoutSideEffects() {
        User user = activeUser("user@example.test");
        String rawUrlToken = "consumed-token";
        PasswordResetToken stored = resetToken(user.getId(), sha256Hex(rawUrlToken), Instant.now().plusSeconds(600));
        stored.setConsumedAt(Instant.now());
        stubResetToken(rawUrlToken, stored, user);

        assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest(rawUrlToken, "Changed-pass-12345!")))
                .isInstanceOf(BusinessValidationException.class);

        verify(userService, never()).setPassword(any(), any(), anyBoolean());
        verify(refreshTokenService, never()).revokeAllForPasswordResetInIdOrder(any());
        verify(tokens, never()).save(any());
    }

    @Test
    void unknownTokenIsRejectedWithoutSideEffects() {
        String rawUrlToken = "unknown-token";
        when(tokens.findByTokenHash(sha256Hex(rawUrlToken))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest(rawUrlToken, "Changed-pass-12345!")))
                .isInstanceOf(BusinessValidationException.class);

        verify(userService, never()).setPassword(any(), any(), anyBoolean());
        verify(refreshTokenService, never()).revokeAllForPasswordResetInIdOrder(any());
        verify(tokens, never()).save(any());
    }

    @Test
    void resetForInactiveAccountFailsClosed() {
        UUID userId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        user.setStatus("INACTIVE");
        String rawUrlToken = "inactive-token";
        PasswordResetToken stored = resetToken(userId, sha256Hex(rawUrlToken), Instant.now().plusSeconds(600));
        stubResetToken(rawUrlToken, stored, user);

        assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest(rawUrlToken, "Changed-pass-12345!")))
                .isInstanceOf(UnauthorizedException.class);

        verify(userService, never()).setPassword(any(), any(), anyBoolean());
        verify(refreshTokenService, never()).revokeAllForPasswordResetInIdOrder(any());
    }

    @Test
    void onlySuccessfullyVerifiedOtpRequestsRecoveryEnrollment() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        user.setOrganizationId(organizationId);
        PasswordResetToken challenge = resetToken(userId, "unused", Instant.now().plusSeconds(600));
        challenge.setOtpHash(new BCryptPasswordEncoder(4).encode("123456"));
        challenge.setOtpExpiresAt(Instant.now().plusSeconds(600));
        Instant recoveryExpiry = Instant.now().plusSeconds(30 * 24 * 60 * 60);
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("user@example.test", organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(challenge));
        when(refreshTokenService.enrollRecovery(sessionId, userId, organizationId))
                .thenReturn(new RefreshTokenService.RecoveryCredential("opaque-proof", recoveryExpiry));

        var result = service.verifyHospitalOtpForRecovery(
                organizationId, user.getEmail(), "123456", userId, sessionId);

        assertThat(result.recovery()).isNotNull();
        assertThat(result.resetToken()).isNull();
        assertThat(result.recovery().secret()).isEqualTo("opaque-proof");
        verify(refreshTokenService).enrollRecovery(sessionId, userId, organizationId);
    }

    @Test
    void failedOtpCannotEnrollRecovery() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        user.setOrganizationId(organizationId);
        PasswordResetToken challenge = resetToken(userId, "unused", Instant.now().plusSeconds(600));
        challenge.setOtpHash(new BCryptPasswordEncoder(4).encode("123456"));
        challenge.setOtpExpiresAt(Instant.now().plusSeconds(600));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("user@example.test", organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.verifyHospitalOtpForRecovery(
                organizationId, user.getEmail(), "654321", userId, UUID.randomUUID()))
                .isInstanceOf(BusinessValidationException.class);

        verify(refreshTokenService, never()).enrollRecovery(any(), any(), any());
    }

    @Test
    void recoveryEnrollmentRejectsAnOtpForADifferentAuthenticatedOwner() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        user.setOrganizationId(organizationId);
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("user@example.test", organizationId))
                .thenReturn(List.of(user));

        assertThatThrownBy(() -> service.verifyHospitalOtpForRecovery(
                organizationId, user.getEmail(), "123456", UUID.randomUUID(), sessionId))
                .isInstanceOf(BusinessValidationException.class);

        verify(users, never()).findByIdForUpdate(any());
        verify(refreshTokenService, never()).enrollRecovery(any(), any(), any());
    }

    @Test
    void expiredOtpCannotEnrollRecovery() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        user.setOrganizationId(organizationId);
        PasswordResetToken challenge = resetToken(userId, "unused", Instant.now().plusSeconds(600));
        challenge.setOtpHash(new BCryptPasswordEncoder(4).encode("123456"));
        challenge.setOtpExpiresAt(Instant.now().minusSeconds(1));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("user@example.test", organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.verifyHospitalOtpForRecovery(
                organizationId, user.getEmail(), "123456", userId, UUID.randomUUID()))
                .isInstanceOf(BusinessValidationException.class);

        verify(refreshTokenService, never()).enrollRecovery(any(), any(), any());
    }

    @Test
    void reusedOtpCannotEnrollRecovery() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        User user = activeUser(userId, "user@example.test");
        user.setOrganizationId(organizationId);
        PasswordResetToken challenge = resetToken(userId, "unused", Instant.now().plusSeconds(600));
        challenge.setOtpHash(new BCryptPasswordEncoder(4).encode("123456"));
        challenge.setOtpExpiresAt(Instant.now().plusSeconds(600));
        challenge.setVerifiedAt(Instant.now());
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("user@example.test", organizationId))
                .thenReturn(List.of(user));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserIdForUpdate(userId)).thenReturn(Optional.of(new UserCredential()));
        when(tokens.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.verifyHospitalOtpForRecovery(
                organizationId, user.getEmail(), "123456", userId, UUID.randomUUID()))
                .isInstanceOf(BusinessValidationException.class);

        verify(refreshTokenService, never()).enrollRecovery(any(), any(), any());
    }

    private static User activeUser(UUID id, String email) {
        User user = new User();
        user.setId(id);
        user.setOrganizationId(UUID.randomUUID());
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail(email);
        user.setStatus("ACTIVE");
        user.setAccountStatus("ACTIVE");
        return user;
    }

    private static User activeUser(String email) {
        return activeUser(UUID.randomUUID(), email);
    }

    private static PasswordResetToken resetToken(UUID userId, String tokenHash, Instant expiresAt) {
        PasswordResetToken token = new PasswordResetToken();
        token.setId(UUID.randomUUID());
        token.setUserId(userId);
        token.setTokenHash(tokenHash);
        token.setExpiresAt(expiresAt);
        token.setCreatedAt(Instant.now());
        return token;
    }

    private void stubResetToken(String rawToken, PasswordResetToken token, User user) {
        String tokenHash = sha256Hex(rawToken);
        when(tokens.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
        when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(tokens.findByTokenHashForUpdate(tokenHash)).thenReturn(Optional.of(token));
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}