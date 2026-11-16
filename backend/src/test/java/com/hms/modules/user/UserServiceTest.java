package com.hms.modules.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.PasswordBreachService;
import com.hms.security.PasswordPolicy;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.service.UserService;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserCredentialRepository credentialRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private PasswordBreachService passwordBreachService;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, credentialRepository, passwordEncoder,
                new PasswordPolicy(8, true, true, true), passwordBreachService);
    }

    @Test
    void unlockAccountClearsLockoutState() {
        UUID userId = UUID.randomUUID();
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setFailedAttempts(5);
        credential.setLockedUntil(Instant.now().plusSeconds(600));
        when(credentialRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(credentialRepository.save(any(UserCredential.class))).thenAnswer(inv -> inv.getArgument(0));

        service.unlockAccount(userId);

        assertThat(credential.getFailedAttempts()).isZero();
        assertThat(credential.getLockedUntil()).isNull();
        verify(credentialRepository).save(credential);
    }

    @Test
    void unlockAccountThrowsWhenNoCredential() {
        UUID userId = UUID.randomUUID();
        when(credentialRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.unlockAccount(userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void setPasswordRejectsWeakPassword() {
        UUID userId = UUID.randomUUID();
        assertThatThrownBy(() -> service.setPassword(userId, "weak", false))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void setPasswordAcceptsStrongPassword() {
        UUID userId = UUID.randomUUID();
        UserCredential credential = new UserCredential();
        credential.setUserId(userId);
        credential.setTokenVersion(1);
        when(credentialRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(credential));
        when(passwordEncoder.encode("Str0ngPassw0rd")).thenReturn("hash");
        when(credentialRepository.save(any(UserCredential.class))).thenAnswer(inv -> inv.getArgument(0));

        service.setPassword(userId, "Str0ngPassw0rd", false);

        assertThat(credential.getPasswordHash()).isEqualTo("hash");
        assertThat(credential.getFailedAttempts()).isZero();
    }
}
