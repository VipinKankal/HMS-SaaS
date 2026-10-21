package com.hms.modules.opd.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.opd.entity.NumberingSequence;
import com.hms.modules.opd.repository.NumberingSequenceRepository;
/**
 * Central generator for human-readable business numbers (UHID, appointment number, OPD number,
 * invoice number, accession number, etc.) backed by the {@code numbering_sequences} table.
 *
 * <p>Runs in an independent transaction so sequence increments are committed even when the calling
 * business transaction later rolls back; gaps are acceptable for these identifiers.</p>
 */
@Service
public class NumberingService {

    private final NumberingSequenceRepository repository;

    public NumberingService(NumberingSequenceRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String next(String sequenceType, UUID organizationId, UUID branchId, String defaultPrefix) {
        if (sequenceType == null || sequenceType.isBlank() || sequenceType.length() > 100
                || (defaultPrefix != null && defaultPrefix.length() > 50)
                || (branchId != null && organizationId == null)) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_NUMBERING_SCOPE", "Invalid numbering namespace");
        }
        repository.lockScope(sequenceType + ":" + organizationId + ":" + branchId);
        NumberingSequence sequence = repository.findForUpdate(sequenceType, organizationId, branchId)
                .orElseGet(() -> {
                    NumberingSequence created = new NumberingSequence();
                    created.setOrganizationId(organizationId);
                    created.setBranchId(branchId);
                    created.setSequenceType(sequenceType);
                    created.setPrefix(defaultPrefix);
                    created.setCurrentValue(0L);
                    created.setResetPolicy("NEVER");
                    created.setCreatedAt(Instant.now());
                    return repository.save(created);
                });

        long current = sequence.getCurrentValue() == null ? 0L : sequence.getCurrentValue();
        if (current < 0 || current == Long.MAX_VALUE) {
            throw new com.hms.common.exception.ConflictException("NUMBERING_EXHAUSTED", "The numbering sequence cannot allocate another value");
        }
        long nextValue = current + 1L;
        sequence.setCurrentValue(nextValue);
        sequence.setUpdatedAt(Instant.now());
        if (sequence.getPrefix() == null) {
            sequence.setPrefix(defaultPrefix);
        }
        repository.save(sequence);

        return format(sequence.getPrefix(), nextValue);
    }

    private String format(String prefix, long value) {
        String body = String.format(java.util.Locale.ROOT, "%06d", value);
        return (prefix == null || prefix.isBlank()) ? body : prefix + body;
    }
}
