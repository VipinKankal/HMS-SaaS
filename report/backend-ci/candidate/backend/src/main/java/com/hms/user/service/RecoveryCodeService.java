package com.hms.modules.user.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.user.entity.RecoveryCode;
import com.hms.modules.user.entity.UserMfa;
import com.hms.modules.user.repository.RecoveryCodeRepository;
import com.hms.modules.user.repository.UserMfaRepository;
/**
 * Service for managing MFA recovery codes.
 */
@Service
public class RecoveryCodeService {

    private static final int CODE_COUNT = 10;
    private static final int CODE_LENGTH = 8;
    private static final String CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // Excluding confusing chars

    private final RecoveryCodeRepository repository;
    private final UserMfaRepository userMfaRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random;

    public RecoveryCodeService(RecoveryCodeRepository repository,
                               UserMfaRepository userMfaRepository,
                               PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.userMfaRepository = userMfaRepository;
        this.passwordEncoder = passwordEncoder;
        this.random = new SecureRandom();
    }

    /**
     * Generates new recovery codes for a user, invalidating any existing unused codes.
     * Returns the plaintext codes (only returned once).
     */
    @Transactional
    public List<String> generateRecoveryCodes(UUID userId) {
        UserMfa userMfa = userMfaRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("MFA_NOT_ENROLLED", "Multi-factor authentication is not set up"));

        if (!Boolean.TRUE.equals(userMfa.getEnabled())) {
            throw new BusinessValidationException("MFA_NOT_ENABLED", "Multi-factor authentication must be enabled before generating recovery codes");
        }

        // Invalidate existing unused codes
        List<RecoveryCode> existingUnused = repository.findUnusedByUserMfaId(userMfa.getId());
        for (RecoveryCode code : existingUnused) {
            code.setUsedAt(Instant.now());
            repository.save(code);
        }

        // Generate new codes
        List<String> codes = generateCodes(CODE_COUNT);
        List<RecoveryCode> newCodes = codes.stream()
                .map(code -> new RecoveryCode(userMfa.getId(), passwordEncoder.encode(code)))
                .collect(Collectors.toList());

        repository.saveAll(newCodes);
        return codes;
    }

    /**
     * Verifies and consumes a recovery code.
     * Returns true if the code was valid and unused.
     */
    @Transactional
    public boolean verifyAndConsumeRecoveryCode(UUID userId, String code) {
        UserMfa userMfa = userMfaRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("MFA_NOT_ENROLLED", "Multi-factor authentication is not set up"));

        List<RecoveryCode> unusedCodes = repository.findUnusedByUserMfaId(userMfa.getId());
        for (RecoveryCode recoveryCode : unusedCodes) {
            if (passwordEncoder.matches(code, recoveryCode.getCodeHash())) {
                recoveryCode.setUsedAt(Instant.now());
                repository.save(recoveryCode);
                return true;
            }
        }
        return false;
    }

    @Transactional(readOnly = true)
    public List<String> getUnusedRecoveryCodeHashes(UUID userId) {
        UserMfa userMfa = userMfaRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("MFA_NOT_ENROLLED", "Multi-factor authentication is not set up"));

        return repository.findUnusedByUserMfaId(userMfa.getId()).stream()
                .map(value -> value.getCodeHash())
                .collect(Collectors.toList());
    }

    /**
     * Deletes all recovery codes for a user. Used when MFA is disabled so the
     * user_mfa row can be removed without violating the recovery-code foreign key.
     */
    @Transactional
    public void deleteRecoveryCodes(UUID userId) {
        userMfaRepository.findByUserId(userId)
                .ifPresent(userMfa -> repository.deleteByUserMfaId(userMfa.getId()));
    }

    private List<String> generateCodes(int count) {
        List<String> codes = new java.util.ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            StringBuilder code = new StringBuilder(CODE_LENGTH);
            for (int j = 0; j < CODE_LENGTH; j++) {
                code.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
            }
            codes.add(code.toString());
        }
        return codes;
    }
}