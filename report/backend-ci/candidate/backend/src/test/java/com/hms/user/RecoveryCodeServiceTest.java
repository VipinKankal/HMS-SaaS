package com.hms.modules.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.user.entity.RecoveryCode;
import com.hms.modules.user.entity.UserMfa;
import com.hms.modules.user.repository.RecoveryCodeRepository;
import com.hms.modules.user.repository.UserMfaRepository;
import com.hms.modules.user.service.RecoveryCodeService;
@ExtendWith(MockitoExtension.class)
class RecoveryCodeServiceTest {

    @Mock private RecoveryCodeRepository repository;
    @Mock private UserMfaRepository userMfaRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private RecoveryCodeService service() {
        return new RecoveryCodeService(repository, userMfaRepository, passwordEncoder);
    }

    @Test
    void generateRecoveryCodesCreatesCodesAndHashesThem() {
        UUID userId = UUID.randomUUID();
        UUID mfaId = UUID.randomUUID();
        UserMfa userMfa = new UserMfa();
        userMfa.setId(mfaId);
        userMfa.setEnabled(true);
        userMfa.setUserId(userId);

        when(userMfaRepository.findByUserId(userId)).thenReturn(Optional.of(userMfa));
        when(passwordEncoder.encode(any())).thenAnswer(invocation -> "hashed_" + invocation.getArgument(0));

        List<String> codes = service().generateRecoveryCodes(userId);

        assertThat(codes).hasSize(10);
        codes.forEach(code -> assertThat(code).hasSize(8));

        ArgumentCaptor<Iterable<RecoveryCode>> captor = ArgumentCaptor.captor();
        verify(repository).saveAll(captor.capture());
        List<RecoveryCode> saved = new ArrayList<>();
        captor.getValue().forEach(saved::add);
        assertThat(saved).hasSize(10);
        saved.forEach(rc -> {
            assertThat(rc.getUserMfaId()).isEqualTo(mfaId);
            assertThat(rc.getCodeHash()).startsWith("hashed_");
            assertThat(rc.getCreatedAt()).isNotNull();
            assertThat(rc.getUsedAt()).isNull();
        });
    }

    @Test
    void generateRecoveryCodesRejectsWhenMfaNotEnabled() {
        UUID userId = UUID.randomUUID();
        UUID mfaId = UUID.randomUUID();
        UserMfa userMfa = new UserMfa();
        userMfa.setId(mfaId);
        userMfa.setEnabled(false);
        userMfa.setUserId(userId);

        when(userMfaRepository.findByUserId(userId)).thenReturn(Optional.of(userMfa));

        assertThatThrownBy(() -> service().generateRecoveryCodes(userId))
                .isInstanceOf(BusinessValidationException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void generateRecoveryCodesInvalidatesExistingUnusedCodes() {
        UUID userId = UUID.randomUUID();
        UUID mfaId = UUID.randomUUID();
        UserMfa userMfa = new UserMfa();
        userMfa.setId(mfaId);
        userMfa.setEnabled(true);
        userMfa.setUserId(userId);

        RecoveryCode oldCode = new RecoveryCode(mfaId, "old_hash");
        oldCode.setCreatedAt(Instant.now().minusSeconds(3600));

        when(userMfaRepository.findByUserId(userId)).thenReturn(Optional.of(userMfa));
        when(repository.findUnusedByUserMfaId(mfaId)).thenReturn(List.of(oldCode));
        when(passwordEncoder.encode(any())).thenAnswer(invocation -> "hashed_" + invocation.getArgument(0));

        service().generateRecoveryCodes(userId);

        assertThat(oldCode.getUsedAt()).isNotNull();
        verify(repository).save(oldCode);
        verify(repository).saveAll(anyList());
    }

    @Test
    void verifyAndConsumeRecoveryCodeAcceptsValidCode() {
        UUID userId = UUID.randomUUID();
        UUID mfaId = UUID.randomUUID();
        UserMfa userMfa = new UserMfa();
        userMfa.setId(mfaId);
        userMfa.setUserId(userId);

        RecoveryCode code = new RecoveryCode(mfaId, "hashed_code");
        code.setCreatedAt(Instant.now());

        when(userMfaRepository.findByUserId(userId)).thenReturn(Optional.of(userMfa));
        when(repository.findUnusedByUserMfaId(mfaId)).thenReturn(List.of(code));
        when(passwordEncoder.matches("code", "hashed_code")).thenReturn(true);

        boolean result = service().verifyAndConsumeRecoveryCode(userId, "code");

        assertThat(result).isTrue();
        assertThat(code.getUsedAt()).isNotNull();
        verify(repository).save(code);
    }

    @Test
    void verifyAndConsumeRecoveryCodeRejectsInvalidCode() {
        UUID userId = UUID.randomUUID();
        UUID mfaId = UUID.randomUUID();
        UserMfa userMfa = new UserMfa();
        userMfa.setId(mfaId);
        userMfa.setUserId(userId);

        RecoveryCode code = new RecoveryCode(mfaId, "hashed_code");
        code.setCreatedAt(Instant.now());

        when(userMfaRepository.findByUserId(userId)).thenReturn(Optional.of(userMfa));
        when(repository.findUnusedByUserMfaId(mfaId)).thenReturn(List.of(code));
        when(passwordEncoder.matches("wrong", "hashed_code")).thenReturn(false);

        boolean result = service().verifyAndConsumeRecoveryCode(userId, "wrong");

        assertThat(result).isFalse();
        assertThat(code.getUsedAt()).isNull();
        verify(repository, never()).save(any());
    }

    @Test
    void verifyAndConsumeRecoveryCodeRejectsAlreadyUsedCode() {
        UUID userId = UUID.randomUUID();
        UUID mfaId = UUID.randomUUID();
        UserMfa userMfa = new UserMfa();
        userMfa.setId(mfaId);
        userMfa.setUserId(userId);

        RecoveryCode code = new RecoveryCode(mfaId, "hashed_code");
        code.setCreatedAt(Instant.now());
        code.setUsedAt(Instant.now());

        when(userMfaRepository.findByUserId(userId)).thenReturn(Optional.of(userMfa));
        when(repository.findUnusedByUserMfaId(mfaId)).thenReturn(List.of());

        boolean result = service().verifyAndConsumeRecoveryCode(userId, "code");

        assertThat(result).isFalse();
    }
}