package com.hms.modules.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.LoginAuditService;
import com.hms.modules.auth.dto.response.MfaSetupResponse;
import com.hms.modules.auth.service.AccessContextService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ExternalServiceException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.modules.user.entity.UserMfa;
import com.hms.modules.user.repository.UserMfaRepository;
import com.hms.modules.user.service.MfaEncryptionService;
import com.hms.modules.user.service.MfaService;
import com.hms.modules.user.service.RecoveryCodeService;
import com.hms.modules.user.service.TotpService;
@ExtendWith(MockitoExtension.class)
class MfaServiceTest {

    @Mock private UserMfaRepository repository;
    @Mock private TotpService totpService;
    @Mock private MfaEncryptionService encryptionService;
    @Mock private LoginAuditService loginAuditService;
    @Mock private AccessContextService accessContextService;
    @Mock private RecoveryCodeService recoveryCodeService;

    private MfaService service(boolean enabled) {
        return new MfaService(repository, totpService, encryptionService, loginAuditService,
                accessContextService, recoveryCodeService, enabled, "HMS SaaS", List.of("SUPER_ADMIN", "COMPANY_ADMIN", "HOSPITAL_OWNER", "HOSPITAL_ADMIN"));
    }

    @Test
    void requiredForReflectsFeatureFlagAndEnrollment() {
        UUID userId = UUID.randomUUID();
        when(repository.existsByUserIdAndEnabledTrue(userId)).thenReturn(true);

        assertThat(service(true).requiredFor(userId)).isTrue();
        assertThat(service(false).requiredFor(userId)).isFalse();
    }

    @Test
    void setupIsRejectedWhenFeatureDisabled() {
        assertThatThrownBy(() -> service(false).setup(UUID.randomUUID(), "user@example.test"))
                .isInstanceOf(BusinessValidationException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void setupFailsClosedWhenNoEncryptionKeyConfigured() {
        when(encryptionService.configured()).thenReturn(false);
        assertThatThrownBy(() -> service(true).setup(UUID.randomUUID(), "user@example.test"))
                .isInstanceOf(ExternalServiceException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void setupGeneratesSecretStoresEncryptedDisabledRecordAndReturnsUri() {
        UUID userId = UUID.randomUUID();
        when(encryptionService.configured()).thenReturn(true);
        when(repository.findByUserId(userId)).thenReturn(Optional.empty());
        when(totpService.generateSecret()).thenReturn("SECRET");
        when(encryptionService.encrypt("SECRET")).thenReturn("ENC");
        when(totpService.otpauthUri("HMS SaaS", "user@example.test", "SECRET")).thenReturn("otpauth://uri");

        MfaSetupResponse response = service(true).setup(userId, "user@example.test");

        assertThat(response.secret()).isEqualTo("SECRET");
        assertThat(response.otpauthUri()).isEqualTo("otpauth://uri");
        ArgumentCaptor<UserMfa> captor = ArgumentCaptor.forClass(UserMfa.class);
        verify(repository).save(captor.capture());
        UserMfa saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getEnabled()).isFalse();
        assertThat(saved.getSecretEncrypted()).isEqualTo("ENC");
        assertThat(saved.getMethod()).isEqualTo("TOTP");
    }

    @Test
    void setupRejectsAlreadyEnabledUser() {
        UUID userId = UUID.randomUUID();
        when(encryptionService.configured()).thenReturn(true);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(enabledRecord(userId)));

        assertThatThrownBy(() -> service(true).setup(userId, "user@example.test"))
                .isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void enableVerifiesCodeAndActivatesRecord() {
        UUID userId = UUID.randomUUID();
        UserMfa record = disabledRecord(userId);
        when(encryptionService.configured()).thenReturn(true);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(totpService.verify("SECRET", "123456")).thenReturn(true);

        service(true).enable(userId, "123456");

        assertThat(record.getEnabled()).isTrue();
        assertThat(record.getConfirmedAt()).isNotNull();
        verify(repository).save(record);
        verify(loginAuditService).record(eq(userId), isNull(), isNull(), eq("MFA_ENABLED"), eq(true), isNull());
    }

    @Test
    void enableRejectsInvalidCode() {
        UUID userId = UUID.randomUUID();
        UserMfa record = disabledRecord(userId);
        when(encryptionService.configured()).thenReturn(true);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(totpService.verify("SECRET", "000000")).thenReturn(false);

        assertThatThrownBy(() -> service(true).enable(userId, "000000"))
                .isInstanceOf(UnauthorizedException.class);

        assertThat(record.getEnabled()).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void disableVerifiesCodeThenDeletesRecord() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(encryptionService.configured()).thenReturn(true);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(totpService.verify("SECRET", "123456")).thenReturn(true);

        service(true).disable(userId, "123456");

        verify(repository).delete(record);
        verify(loginAuditService).record(eq(userId), isNull(), isNull(), eq("MFA_DISABLED"), eq(true), isNull());
    }

    @Test
    void verifyLoginAcceptsValidCodeAndUpdatesLastUsed() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(recoveryCodeService.verifyAndConsumeRecoveryCode(userId, "123456")).thenReturn(false);
        when(totpService.verifyAndGetCounter("SECRET", "123456")).thenReturn(1L);

        service(true).verifyLogin(userId, "123456");

        assertThat(record.getLastUsedAt()).isNotNull();
        verify(repository).save(record);
    }

    @Test
    void verifyLoginRejectsInvalidCodeAndAudits() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(recoveryCodeService.verifyAndConsumeRecoveryCode(userId, "000000")).thenReturn(false);
        when(totpService.verifyAndGetCounter("SECRET", "000000")).thenReturn(null);

        assertThatThrownBy(() -> service(true).verifyLogin(userId, "000000"))
                .isInstanceOf(UnauthorizedException.class);

        verify(loginAuditService).record(eq(userId), isNull(), isNull(), eq("LOGIN"), eq(false), eq("MFA_INVALID"));
        verify(repository, never()).save(any());
    }

    private static UserMfa disabledRecord(UUID userId) {
        return record(userId, false);
    }

    private static UserMfa enabledRecord(UUID userId) {
        return record(userId, true);
    }

    private static UserMfa record(UUID userId, boolean enabled) {
        UserMfa r = new UserMfa();
        r.setId(UUID.randomUUID());
        r.setUserId(userId);
        r.setMethod("TOTP");
        r.setSecretEncrypted("ENC");
        r.setEnabled(enabled);
        r.setCreatedAt(Instant.now());
        r.setUpdatedAt(Instant.now());
        return r;
    }

    @Test
    void verifyLoginRejectsReplayedCode() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(recoveryCodeService.verifyAndConsumeRecoveryCode(userId, "123456")).thenReturn(false);
        when(totpService.verifyAndGetCounter("SECRET", "123456")).thenReturn(1L);

        // First successful verification
        service(true).verifyLogin(userId, "123456");

        // Second attempt with same code should be rejected as replay
        assertThatThrownBy(() -> service(true).verifyLogin(userId, "123456"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Multi-factor code has already been used");

        verify(repository, times(1)).save(record);
    }

    @Test
    void verifyLoginAcceptsLaterTimeStepAfterEarlierConsumed() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(recoveryCodeService.verifyAndConsumeRecoveryCode(userId, "123456")).thenReturn(false);

        // First verification with counter 1
        when(totpService.verifyAndGetCounter("SECRET", "123456")).thenReturn(1L);
        service(true).verifyLogin(userId, "123456");

        // Second verification with counter 2 (later time-step) should succeed
        when(totpService.verifyAndGetCounter("SECRET", "789012")).thenReturn(2L);
        service(true).verifyLogin(userId, "789012");

        assertThat(record.getLastVerifiedCounter()).isEqualTo(2L);
        assertThat(record.getLastUsedAt()).isNotNull();
        verify(repository, times(2)).save(record);
    }

    @Test
    void verifyLoginRejectsInvalidCodeWithoutConsumingCounter() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        when(encryptionService.decrypt("ENC")).thenReturn("SECRET");
        when(recoveryCodeService.verifyAndConsumeRecoveryCode(userId, "000000")).thenReturn(false);
        when(totpService.verifyAndGetCounter("SECRET", "000000")).thenReturn(null);

        assertThatThrownBy(() -> service(true).verifyLogin(userId, "000000"))
                .isInstanceOf(UnauthorizedException.class);

        // Counter should not be updated on failed verification
        verify(repository, never()).save(any());
    }

    @Test
    void verifyLoginFirstUsesRecoveryCodeThenTOTP() {
        UUID userId = UUID.randomUUID();
        UserMfa record = enabledRecord(userId);
        when(repository.findByUserId(userId)).thenReturn(Optional.of(record));
        // First verification with recovery code succeeds
        lenient().when(recoveryCodeService.verifyAndConsumeRecoveryCode(userId, "RECOVERY123")).thenReturn(true);

        service(true).verifyLogin(userId, "RECOVERY123");

        verify(recoveryCodeService).verifyAndConsumeRecoveryCode(userId, "RECOVERY123");
        verify(totpService, never()).verifyAndGetCounter(any(), any());
        verify(repository).save(record);
    }

    @Test
    void isPrivilegedRoleReturnsTrueForConfiguredRoles() {
        assertThat(service(true).isPrivilegedRole(Set.of("SUPER_ADMIN"))).isTrue();
        assertThat(service(true).isPrivilegedRole(Set.of("COMPANY_ADMIN"))).isTrue();
        assertThat(service(true).isPrivilegedRole(Set.of("HOSPITAL_OWNER"))).isTrue();
        assertThat(service(true).isPrivilegedRole(Set.of("HOSPITAL_ADMIN"))).isTrue();
    }

    @Test
    void isPrivilegedRoleReturnsFalseForNonPrivilegedRoles() {
        assertThat(service(true).isPrivilegedRole(Set.of("DOCTOR"))).isFalse();
        assertThat(service(true).isPrivilegedRole(Set.of("RECEPTIONIST"))).isFalse();
        assertThat(service(true).isPrivilegedRole(Set.of("LAB_TECHNICIAN"))).isFalse();
        assertThat(service(true).isPrivilegedRole(Set.of("RADIOLOGIST"))).isFalse();
        assertThat(service(true).isPrivilegedRole(Set.of())).isFalse();
        assertThat(service(true).isPrivilegedRole(null)).isFalse();
    }
}