package com.hms.master;

import com.hms.clinical.*;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.common.security.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class GlobalCatalogSecurityTest {
    final AuthorizationService authorization = new AuthorizationService();
    final GenderMasterRepository genders = mock(GenderMasterRepository.class);
    final BloodGroupMasterRepository bloodGroups = mock(BloodGroupMasterRepository.class);
    final DiagnosisMasterRepository diagnoses = mock(DiagnosisMasterRepository.class);
    final GenderMasterService genderService = new GenderMasterService(genders, authorization);
    final BloodGroupMasterService bloodService = new BloodGroupMasterService(bloodGroups, authorization);
    final DiagnosisMasterService diagnosisService = new DiagnosisMasterService(diagnoses, authorization);
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void hospitalAdministratorCannotChangeGlobalClinicalCatalogs() {
        var user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                Set.of("HOSPITAL_ADMIN"), Set.of(), 0L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        assertThatThrownBy(() -> genderService.create(new GenderMasterRequest("X", "X", "ACTIVE"))).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(() -> bloodService.update(UUID.randomUUID(), new BloodGroupMasterRequest("X", "X", "ACTIVE"))).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(() -> diagnosisService.create(new DiagnosisMasterRequest("X", "X", "ACTIVE"))).isInstanceOf(AuthorizationException.class);
        verifyNoInteractions(genders, bloodGroups, diagnoses);
    }

    @Test void unauthenticatedCatalogReadsAreRejectedBeforeRepositoryAccess() {
        assertThatThrownBy(() -> genderService.list(null, 0, 20)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> bloodService.get(UUID.randomUUID())).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> diagnosisService.list(null, 0, 20)).isInstanceOf(UnauthorizedException.class);
        verifyNoInteractions(genders, bloodGroups, diagnoses);
    }
}
