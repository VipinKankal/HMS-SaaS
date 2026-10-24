package com.hms.modules.receptionist.service;

import com.hms.common.response.PageResponse;
import com.hms.modules.patient.dto.response.PatientResponse;
import com.hms.modules.patient.entity.PatientContact;
import com.hms.modules.patient.repository.PatientContactRepository;
import com.hms.modules.patient.service.PatientService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReceptionistPatientDirectoryServiceTest {
    private final PatientService patients = mock(PatientService.class);
    private final PatientContactRepository contacts = mock(PatientContactRepository.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final ReceptionistPatientDirectoryService service = new ReceptionistPatientDirectoryService(
            patients, contacts, authorization);

    @Test
    void returnsPrimaryMobileForPatientsFromAuthorizedPatientSearch() {
        UUID id = UUID.randomUUID();
        PatientResponse patient = new PatientResponse(id, UUID.randomUUID(), "UHID-1", "Asha", null,
                "Patil", null, UUID.randomUUID(), null, null, null, "ACTIVE", null,
                Instant.now(), Instant.now());
        when(patients.list("asha", null, null, null, null, 0, 25))
                .thenReturn(PageResponse.of(List.of(patient), 0, 25, 1, 1));
        PatientContact mobile = new PatientContact();
        mobile.setPatientId(id);
        mobile.setContactValue("9876501001");
        when(contacts.findMobileContactsForPatients(List.of(id))).thenReturn(List.of(mobile));

        var result = service.list("asha", null, 0, 25);

        verify(authorization).requirePermission("RECEP_PATIENT_VIEW");
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content()).singleElement().satisfies(row -> {
            assertThat(row.uhid()).isEqualTo("UHID-1");
            assertThat(row.phone()).isEqualTo("9876501001");
        });
    }
}
